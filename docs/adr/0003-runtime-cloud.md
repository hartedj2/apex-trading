# ADR 0003: Primary runtime cloud

Status: Accepted

## Decision
AWS: EKS, MSK (or Redpanda), RDS PostgreSQL Multi-AZ, ElastiCache Redis, S3 with Apache Iceberg and Object Lock.
Infrastructure is managed with Terraform under `infra/terraform`.

## Consequences
- Terraform AWS provider modules, IAM roles for service accounts (IRSA), and KMS customer-managed keys.
- Dual-AZ VPC with private subnets for compute and data, and no public compute IPs.
- Direct Connect is the path to colocation or broker connectivity if and when it is needed.
