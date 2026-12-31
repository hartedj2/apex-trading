# Terraform

Phase 1 infrastructure for AWS (ADR 0003). Start with `envs/dev`:

```
cd infra/terraform/envs/dev
terraform init
terraform plan
```

Status: skeleton for the dual-AZ VPC only. It has **not** been validated against a live account. Still to add:
EKS, MSK/Redpanda, RDS Postgres Multi-AZ, ElastiCache, KMS CMKs, S3 + Object Lock (WORM) buckets, Direct Connect,
and a remote state backend.
