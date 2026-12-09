# Redis Lua Scripting

A Redis Lua script runs on the server and lets a Java application make a decision using
Redis data and apply the result in one atomic operation. Redis embeds Lua 5.1.

If you have never seen Lua: it is a small scripting language, and a Redis script is just
a text blob — like a stored procedure, but much smaller. Before Redis runs your script it
fills two arrays for you: `KEYS` holds the Redis key names you pass in, `ARGV` holds all
other values you pass in. Everything in the script is either ordinary Lua or
`redis.call('COMMAND', ...)` — running a Redis command from inside the script. Start with
one key, one argument, and one return value.

## 1. Why scripts exist

Suppose worker A checks that it owns a refresh lease with `GET`. Before A sends `DEL`,
the lease expires and worker B acquires it. A's `DEL` now deletes B's lease. Redis makes
each command atomic, so the race lives in the gap between commands.

Putting the comparison and deletion in one script closes that gap. Other clients'
commands cannot interleave on the Redis node executing the script. That also means a
slow script delays other clients on that node. If a script errors after writing, Redis
keeps the earlier writes.

## 2. The language subset you'll actually use

Here is the script the lab uses to release a refresh lease.

```java title="RedisUseCases.java — lease-release script"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:49:60"
```

Read it from the inside out. `redis.call('GET', KEYS[1])` runs the Redis `GET` command
(read the value of a key) and converts its reply to a Lua value. With the default command
reply conversion, an absent key yields Lua `false`, so it cannot match the owner token
string. If the tokens match, `DEL` (delete the key) returns the number of keys deleted.
The script always returns an integer, so the Java caller can distinguish success (`1`)
from a missing lease or different owner (`0`).

Two type details in the declaration matter. `DefaultRedisScript<Long>` is the Java type
`redis.execute(...)` returns, and `Long.class` tells Spring how to decode the script's
reply — Lua numbers come back as Redis integers, which decode to Java `Long`.

Commands used in scripts on this page: `GET`/`SET`/`DEL` (read, write, delete a key),
`EXPIRE` (attach a time-to-live), `INCR` (atomic counter increment), `HEXISTS`/`HLEN`/`HSET`
(hash field exists / field count / write a field), `ZADD`/`ZCARD`/`ZREMRANGEBYSCORE`
(sorted-set add / size / remove members by score range). See
[Redis data structures](concepts.md#4-redis-data-structures-usage-matrix) for details.

| Lua | What to look for as a Java developer |
|---|---|
| `local n = ...` | Declares a local variable. Use `local` for scratch values in the Redis sandbox. |
| `KEYS[1]`, `ARGV[1]` | Array-style tables start at 1. An absent entry is `nil`. |
| `if ... then ... elseif ... else ... end` | Branches use keywords in place of braces. |
| `==`, `~=`, `and`, `or`, `not` | Equality, inequality, and short-circuit logic. Only `false` and `nil` are falsy. Both `0` and `""` are truthy. |
| `tonumber(ARGV[1])` | Converts text before arithmetic or numeric comparison. Invalid text yields `nil`. Compare two strings lexically or two numbers numerically. Ordering a string against a number raises an error. |
| `a .. b` | Concatenates strings. Keep the complete names of Redis keys in `KEYS`. |
| `{a, b}`, `ipairs(t)` | A table can hold a sequence. `ipairs` and Redis array reply conversion stop at the first `nil`. Use dense sequences for fixed-shape replies. |

Redis commands have their own return types. For example, `HEXISTS` produces `0` or `1`,
so test its result with `== 0` or `== 1` explicitly. The [Redis Lua API](https://redis.io/docs/latest/develop/programmability/lua-api/)
documents the conversions.

## 3. The `execute` → `EVAL` contract

```java title="RedisUseCases.java — Spring Data Redis call site"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:131:138"
```

| Java input | What Redis receives | How Lua uses it |
|---|---|---|
| `RELEASE` | Script SHA or source text | Code to execute |
| `List.of(key("refresh", lease.productId()))` | One key and a key count of `1` | `KEYS[1]` is the full lease key |
| `lease.owner().toString()` | One argument containing the owner token | `ARGV[1]` is compared with the stored value |
| `Long.class` in the script declaration | A client-side result type | Spring decodes the integer reply as a Java `Long` |

With real values, that `execute` call sends Redis this one request:

```text
EVAL "if redis.call('GET', KEYS[1]) == ARGV[1] then ..." 1 "app:refresh:9f2c" "3fa8-uuid"
                                                          ↑
                              numkeys — tells Redis "the next 1 value is a key;
                              everything after it is an argument"
```

The wire layout is `EVAL script numkeys key1 ... arg1 ...`. The number of keys and the
number of arguments are independent. Pass each argument as a separate vararg. If you
already have a list of argument strings, pass its array via `args.toArray(String[]::new)`.
Passing the list itself supplies one argument and can fail serialization.

Key and argument counts do not need to match:

```java
// 1 key, 2 args — fine
redis.execute(CART, List.of(cartKey), productId, "5");

// 1 key, 1 arg — fine
redis.execute(RELEASE, List.of(lockKey), ownerToken);

// 3 keys, 0 args — fine
redis.execute(SCRIPT, List.of(k1, k2, k3));

// 0 keys, 2 args — legal (but the script has no declared keys, so don't touch any)
redis.execute(SCRIPT, List.of(), "a", "b");
```

Each vararg after the key list is one `ARGV` entry:

```java
// correct — two varargs → ARGV[1] = "abc", ARGV[2] = "120"
redis.execute(SCRIPT, List.of(key), "abc", "120");

// wrong — this passes ONE arg (a List object), not two ARGV values
redis.execute(SCRIPT, List.of(key), List.of("abc", "120"));
//   → ARGV[1] is the whole serialized list; ARGV[2] does not exist
```

`StringRedisTemplate` serializes keys and string arguments as UTF-8 by default. Convert
UUIDs and numbers to strings explicitly, as the lab does. With a generic `RedisTemplate`,
check the configured key and value serializers. A serializer that adds quotes or binary
metadata changes the bytes seen by Lua, so even visually identical owner tokens can
fail equality. Spring also supports explicit argument and result serializers.
[Spring Data Redis scripting reference](https://docs.spring.io/spring-data/redis/reference/redis/scripting.html)

## 4. KEYS vs ARGV — the rule

Pass **every full Redis key name** in `KEYS`. Pass other data, such as TTLs, owner tokens,
and hash field names, in `ARGV`. A cart hash is a key, and the product ID inside the hash
is a field.

In Redis Cluster, declare all keys for a script in one hash slot. For example,
`{order:42}:items` and `{order:42}:total` share the hash tag `order:42`. If you need both,
construct both names in Java and pass both in the key list. A script that builds a key
from `ARGV`, appends a suffix to `KEYS[1]`, or extracts a key name from a stored value
violates the scripting key contract even if it happens to work on standalone Redis.
[Redis EVAL key arguments](https://redis.io/docs/latest/commands/eval/)

## 5. Errors and retries

`redis.call` aborts the script on a Redis command error, such as `WRONGTYPE` when
`GET` receives a hash key. The Java caller gets an exception. `redis.pcall` returns a
Lua table with an `err` field so the script can handle a specific command failure.
A missing value from `GET` is an ordinary reply.

Validate inputs before the first write. For example, if an increment succeeds and a
later `EXPIRE` rejects an invalid TTL, the increment remains and a newly created
counter may have no expiry. Check a TTL's unit, integer range, and sign at the
application boundary or in the script when multiple callers share it.

A Java timeout leaves the outcome unknown — Redis may already have applied the script
when the caller stops waiting, so retrying an increment can count the request twice.

The fix for "must not apply twice" is a stable operation ID: the caller generates
`opId` once per *operation* (not per attempt) and the script stores `applied:opId → result`
in the same atomic step as the real work — on a retry it finds the marker and returns the
stored result instead of re-executing. Keep the marker's TTL longer than your longest
retry window.

And remember the boundary: Redis atomicity covers Redis operations on the executing node.
Database writes, HTTP calls, and durability across failover have their own guarantees.

## 6. Return type mapping

Use a consistent reply shape for every successful branch. (RESP is Redis's wire
protocol — the encoding commands and replies travel in. Spring Data Redis uses RESP2
by default.) These are the usual mappings with RESP2 and Spring Data Redis.

| Lua return | Script result type | Java interpretation |
|---|---|---|
| `0`, `1`, or a count | `Long.class` | Integer reply as a `Long`. Prefer explicit integer status codes for flag-like results. |
| String | `String.class` | Decoded using the configured result serializer. |
| Dense array table | `List.class` | Array reply as a list. Validate its length and the types of its elements. |
| `true` or `false` | Depends on the chosen contract | RESP2 encodes these as integer `1` and null, respectively. RESP3 has native booleans. |
| `nil` | Nullable result | Null at the top level. A `nil` entry terminates a Lua array reply. |
| `redis.error_reply(...)` | Error reply | The Java client surfaces a command failure. |

Lua 5.1 numbers are doubles. A numeric return under RESP2 truncates any fractional
part. Return decimal text if you need a fractional result and parse it in Java.
For exact identifiers or 64-bit values outside Lua's safe integer range, keep their
text form when possible. [Redis Lua reply conversion](https://redis.io/docs/latest/develop/programmability/lua-api/#data-type-conversion)

## 7. `EVAL` vs `EVALSHA`

For an ordinary direct `execute` call, Spring Data Redis tries `EVALSHA` and sends the
script body with `EVAL` on `NOSCRIPT`. A restart, failover, or script cache flush can
produce a cache miss. The SHA is derived from the script text. Reusing a static
`DefaultRedisScript` or a singleton `RedisScript` bean also avoids recomputing the SHA
on every call. Keep the source constant and put request-specific values in `ARGV`.
For a longer script, use a classpath `.lua` resource configured on a singleton bean.
[Spring Data Redis scripting reference](https://docs.spring.io/spring-data/redis/reference/redis/scripting.html)

A busy-script threshold allows Redis to report `BUSY` to most other commands while the
script continues running. It does not stop the script. `SCRIPT KILL` can stop a script
only before its first write. Keep the amount of work bounded by the input and the
complexity of each Redis command. [Redis scripting execution and limits](https://redis.io/docs/latest/develop/programmability/#maximum-execution-time)

## 8. Try the release script locally

On a local development Redis, seed a short-lived key and try releasing it with a
different token, then with the token that owns it. The first call returns `0` and
leaves the key intact. The second returns `1` and deletes it. Repeating the second
call returns `0`.

```bash
redis-cli SET lab:lua-demo:lease owner-b EX 120
redis-cli EVAL "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) end return 0" 1 lab:lua-demo:lease owner-a
redis-cli GET lab:lua-demo:lease
redis-cli EVAL "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) end return 0" 1 lab:lua-demo:lease owner-b
redis-cli EXISTS lab:lua-demo:lease
```

For a script stored in a file, the equivalent CLI shape is
`redis-cli --eval script.lua key1 key2 , arg1 arg2`. The comma separates keys from
arguments. In Java integration tests, assert both the decoded reply and the final
Redis state. The [Redis test guide](tests.md) covers the lab's integration tests.

| Symptom | What to check |
|---|---|
| A known token returns `0` | Confirm the key exists and compare the exact serialized bytes. Check whether the lease expired. |
| `WRONGTYPE` | Run `TYPE` on the declared key and check whether the key namespace overlaps another feature. |
| `CROSSSLOT` | Check the slot of each declared key with `CLUSTER KEYSLOT`. |
| Slow requests across several clients | Inspect `SLOWLOG GET` and the complexity of the commands and loops in the script. `redis.log(redis.LOG_NOTICE, ...)` writes to the Redis server log. |

## 9. Choose the smallest Redis operation

| Need | Redis operation |
|---|---|
| Acquire a short-lived lease if the key is absent | `SET ... NX PX` |
| Read a string and update its expiry | `GETEX` |
| Read, branch, and write atomically across a few keys in one slot | Lua |
| Make a decision in Java and detect a concurrent update | `WATCH` with `MULTI`/`EXEC` and bounded retries — `WATCH` monitors keys; `EXEC` aborts if any changed since |
| Reduce round trips for independent commands | Pipelining |
| Work through a large keyspace | Client-side `SCAN` and bounded batches |

### Fixed-window counter with expiry

```java title="RedisUseCases.java — increment and attach expiry"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:38:48"
```

```java title="RedisUseCases.java — choose the window in Java"
--8<-- "modules/31-redis/src/main/java/lab/redis/usecases/RedisUseCases.java:104:108"
```

Java puts the minute in the key, sends the TTL as the string `"120"`, and compares
the returned count with the limit. Redis's `EXPIRE` parses the TTL argument itself.
Lua needs `tonumber` when Lua performs the arithmetic or comparison. With
application-owned counters that only increment from an absent key, `n == 1` marks
the first increment. Attaching expiry on that branch avoids extending it on every
request. The script counts rejected requests too, since Java checks the limit after
incrementing.

For the cart and leaderboard examples, see [the four scripts in the lab](concepts.md#reading-the-four-lua-scripts).
The [sliding-window exercise](exercises.md) combines expiry cleanup, counting, and
admission in one operation.

??? question "Why can retrying an atomic rate-limit script count a request twice?"

    Atomicity prevents another command from interleaving during one execution. If
    the first call timed out after applying its increment, the retry is a second
    execution. Test this failure by simulating a lost response and resubmitting
    the same operation ID.

## Related

- [Redis concepts](concepts.md)
- [Check-then-act review](code-review.md#check-then-act-refresh-lease)
- [Slow Redis operations review](code-review.md#slow-redis-operations)
- [Redis exercises](exercises.md)
