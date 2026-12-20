# Mock Interview 1

𝗖𝗼𝗿𝗲 𝗝𝗮𝘃𝗮

 - What is the difference between HashMap and ConcurrentHashMap internally?
 - How does the JVM memory model work? Heap, Stack, Metaspace explained.
 - Explain double-checked locking in Singleton. Why do you need volatile?
 - What is the difference between Comparable and Comparator?
 - How does garbage collection work? When would you choose G1GC over ZGC?
 - What is ThreadLocal and where does it cause memory leaks?
 - What is the difference between volatile and synchronized?

𝗦𝗽𝗿𝗶𝗻𝗴 𝗕𝗼𝗼𝘁 𝗮𝗻𝗱 𝗠𝗶𝗰𝗿𝗼𝘀𝗲𝗿𝘃𝗶𝗰𝗲𝘀

 - How does @Transactional work internally? Where does it silently fail?
 - What happens inside Spring Boot during startup?
 - What is the difference between @Component, @Service and @Repository?
 - How does Dependency Injection work internally in Spring?
 - RestTemplate vs WebClient when do you choose which?
 - How do you implement Global Exception Handling in Spring Boot?
 - What is the difference between monolithic and microservices architecture?
 - How do microservices communicate? When REST, when Kafka?

𝗞𝗮𝗳𝗸𝗮 𝗮𝗻𝗱 𝗠𝗲𝘀𝘀𝗮𝗴𝗶𝗻𝗴

 - Why Kafka over RabbitMQ? When would you choose RabbitMQ?
 - Consumer crashes mid-processing. Message already consumed. What happens?
 - How do you maintain message ordering across partitions?
 - What is idempotency in distributed systems and why does it matter?

𝗗𝗮𝘁𝗮𝗯𝗮𝘀𝗲 𝗮𝗻𝗱 𝗝𝗣𝗔

 - What is the N+1 problem? How do you detect and fix it?
 - Two transactions updating same row simultaneously. One silently overwrites. How do you prevent this?
 - First level vs second level cache in Hibernate what is the difference?
 - How does indexing work? When does an index hurt performance?
 - What are ACID properties? Explain with a banking transaction example.

𝗦𝘆𝘀𝘁𝗲𝗺 𝗗𝗲𝘀𝗶𝗴𝗻

 - Design a Payment Processing System handling 10,000 TPS
 - Design a Rate Limiter for a public API
 - Design a Notification System for email, SMS and push
 - Design a URL Shortener like Bit.ly
- Design a Chat Application like WhatsApp
 - Design an E-commerce Checkout System

𝗗𝗦𝗔

 - Implement LRU Cache
 - Find the maximum sum of any contiguous subarray
 - Detect if a linked list contains a cycle
 - Merge K sorted linked lists into one sorted list
 - Given course prerequisites, determine if all courses can be finished

# Mock Interview 2

Round 1: Core Java & DSA
1️⃣ Explain the Singleton Design Pattern. How can you break a Singleton implementation?
2️⃣ HashMap vs TreeMap – internal implementation and differences.
3️⃣ Write a multithreading program to print odd and even numbers alternately.
4️⃣ Solve the Minimum Platforms problem using a Greedy approach.
5️⃣ Predict the output of Java code snippets involving Collections, Strings, and Multithreading.
🔹 Round 2: Advanced Java & System Design
1️⃣ Explain Java 8 features and Stream API internals.
2️⃣ How does TreeMap work internally? Explain custom compareTo implementation.
3️⃣ Design a system capable of processing billions of records.
4️⃣ Explain Quick Sort with time and space complexity.
5️⃣ Discuss your previous projects, architecture, technical challenges, and design decisions.
🔹 Round 3: VP Round – System Design & Problem Solving
1️⃣ Design an end-to-end architecture for a real-world microservices application.
2️⃣ How would you design an Idempotent POST API?
3️⃣ Solve Longest Substring Without Repeating Characters using Sliding Window.
4️⃣ How would you implement centralized logging and monitoring using Splunk?
5️⃣ How would you design a scalable system capable of handling 1 million requests per minute?
🔹 Round 4: Executive Director – Leadership & Technical Vision
1️⃣ Explain your project architecture and major technical contributions.
2️⃣ How do you handle critical production issues and technical challenges?
3️⃣ How do you make architectural decisions and manage trade-offs?
4️⃣ Describe a situation where you handled a technical disagreement.
5️⃣ How is AI transforming modern software engineering, and which AI tools do you use?

# Mock Interview 3
Introduction
Why use Redis instead of Postgres for your PII data?
Redis cache compared to Postgres tradeoff? Can Postgres store data in RAM? When will you decide to store data in Redis? 
CQRS pattern? 
Materialized View pattern?
Outbox/inbox pattern?
Transactional? ACID?
Saga?
Idempotency? How to create an idempotency key?
Caching strategies?
TTL short and long trade-off?
CDN?
Design a get-users API, and its query to the PostgreSQL database is too expensive (20% CPU each time the query runs); they really update the user info. Then explain why/tradeoff. They will ask more questions about your design.
We can use redis to cache the users data
How to apply security to that API?
Do you have any questions?