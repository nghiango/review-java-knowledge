# SAA-C03 Domain 1 — Security

This domain represents **30%** of scored content. For each scenario, identify the principal,
action, resource, network path, and data classification. A successful network connection
and a permitted AWS API call are different checks. [Official domain 1 objectives](https://docs.aws.amazon.com/aws-certification/latest/solutions-architect-associate-03/solutions-architect-associate-03-domain1.html)

## 1.1 Identity and multi-account access

| Need | Mechanism | What to verify |
|---|---|---|
| People need access across accounts | IAM Identity Center or configured federation | Group assignments, permission sets, short-lived sessions, and MFA. Reserve the root user for tasks requiring it and protect root credentials. |
| A workload needs AWS API access | Execution or workload IAM role with temporary STS credentials | Trust policy allows the correct service or identity to assume the role. Role permissions scope its actions and resources. |
| Account A workload uses a role in B | Cross-account role assumption | Caller may call `sts:AssumeRole` on the role, B trusts the caller, and the assumed role has resource access. Conditions can constrain the assumption. |
| An AWS resource accepts an account or role directly | Resource policy, such as an S3 bucket policy | Evaluate resource and identity permissions in the relevant accounts, plus endpoint and key policies where applicable. |
| Organization needs a maximum permission boundary | AWS Organizations SCP | An SCP constrains applicable principals in member accounts. Grants still come from applicable IAM or resource policies. |
| Teams need repeatable account setup | Control Tower and account guardrails | Separate production, development, and security/logging responsibilities. Review delegated administration and exceptions. |

An explicit deny in an applicable policy wins. A permissions boundary limits an IAM
identity's effective identity-based grants. Session policies can further restrict temporary
credentials. Resource policy evaluation has nuances based on principal and account, so
identify the exact principal ARN before explaining a denial. For common cross-account
S3 reads, reason about both accounts and separately about KMS.

**Worked example.** An ECS task in account A gets 403 on a document in account B. Verify the
task role rather than the task execution role. Check the key and object ARN, bucket policy,
role permission, and any restrictive endpoint or organization policy. For SSE-KMS with a
customer managed key, also check whether the caller can decrypt through the IAM policy and
the key's cross-account authorization. More network reachability does not resolve a policy denial.
[IAM evaluation](https://docs.aws.amazon.com/IAM/latest/UserGuide/reference_policies_evaluation-logic.html) ·
[KMS cross-account permissions](https://docs.aws.amazon.com/kms/latest/developerguide/key-policy-modifying-external-accounts.html)

## 1.2 Workload and network boundaries

```mermaid
flowchart LR
    Client["Internet client"] -->|"HTTPS"| Edge["Public ALB and optional WAF"]
    Edge -->|"app port allowed from ALB security group"| App["Private app subnets in multiple AZs"]
    App -->|"database port allowed from app security group"| DB["Isolated database subnets"]
    App -->|"supported AWS API access"| Endpoint["VPC endpoints"]
    App -->|"needed external egress"| NAT["NAT path"]
```

| Design question | Choice and trade-off |
|---|---|
| Is a subnet public? | Its routing includes a path to an internet gateway. Instances also need appropriate addresses and rules for direct internet communication. |
| What allows a private workload to initiate outbound IPv4 internet connections? | A suitable NAT and routing path, subject to security rules. An internet-facing ALB can accept inbound requests for private targets. |
| What authorizes traffic at instance, task, or ENI boundaries? | Security groups are stateful. Reference another group's identity where supported and open only the application or database ports required. |
| What filters at the subnet boundary? | Network ACLs are stateless and ordered. Account for the return path and ephemeral ports. |
| What keeps AWS API traffic private? | Gateway endpoints for supported S3 and DynamoDB paths, or interface endpoints for supported services. Check DNS, routes, security groups, and endpoint policies. |
| What secures hybrid connectivity? | Site-to-Site VPN provides IPsec encryption. Direct Connect provides private connectivity with different performance characteristics. Evaluate encryption separately, such as a supported VPN design over Direct Connect. |
| What authenticates customers? | Cognito can provide application identity. IAM Identity Center is for workforce access to accounts and supported applications. |

Choose **WAF** for web request filtering and **Shield** for DDoS protection. **GuardDuty**
finds suspicious activity, **Inspector** identifies supported workload vulnerabilities,
**Macie** helps discover sensitive data in S3, and **Security Hub** brings findings and
security posture together. CloudTrail records API activity. AWS Config tracks supported
resource configuration and compliance over time. Match the product to the evidence needed.

**Shared responsibility.** AWS operates the underlying cloud. Customers configure identities,
data, and workloads. On EC2, you generally manage the guest OS and its patches. Managed
services shift infrastructure duties toward AWS, while your data access and retention decisions remain.

## 1.3 Data protection and recovery controls

| Requirement | Approach | Common trap |
|---|---|---|
| Encrypt center-to-client traffic | TLS with ACM-managed certificates where supported. Decide where TLS terminates and whether to encrypt the next hop. | Assuming a public certificate secures every downstream connection. |
| Control at-rest key access | SSE-KMS with the appropriate key type, key policy, identity permissions, and grants as needed. | Confusing authorization to the encrypted object with decryption authorization. |
| Rotate credentials | Secrets Manager for managed rotation workflows where supported. Use Parameter Store for configuration and suitable secure parameters. | Assuming the application automatically refreshes a cached secret. |
| Protect accidental overwrite | S3 versioning, backups, and tested recovery with appropriate retention. | Assuming replication recovers every earlier version or stops corruption. |
| Enforce retention for objects | S3 Object Lock where required, plus documented retention and legal-hold procedures. | Treating a lifecycle expiration rule as immutable retention. |
| Reduce exposure from temporary access | Short-lived presigned URLs with the narrow method and object required, and controlled signing permissions. | Treating the URL as harmless once shared. It carries the ability to make the signed request. |

Match controls to the data classification and ownership. Record audit events at the right
level, including relevant CloudTrail data events if object access must be audited. Test restores
with the corresponding encryption keys and policies. Rotating a key or renewing a certificate
has different consequences from revoking credentials or replacing access grants.

??? question "Practice — Choose controls for access without public exposure"
    A private task must read objects from one same-Region S3 bucket. It uses a NAT gateway
    today. The data owner also wants to limit which principals can read the bucket. What changes help?

    Add an appropriate S3 gateway endpoint in the task subnet route tables. Scope the task
    role, bucket policy, and endpoint policy for the required operation. Verify the effective
    KMS permissions when applicable. An endpoint changes the route, while policies decide access.

??? question "Practice — Which AWS service supplies the evidence?"
    Security needs to find sensitive document contents, identify who changed a bucket policy,
    and see when the bucket configuration drifted. Which service supports each task?

    Macie for supported sensitive-data discovery in S3, CloudTrail for the API activity,
    and Config for resource configuration history. Each answers a different question.

## Related

- [SAA-C03 study plan](../solutions-architect-associate.md)
- [Resilience and recovery](resilience.md)
