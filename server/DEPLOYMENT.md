# 🚀 Deployment Guide - Customer Management API

This guide covers the supported deployment flow for the Spring Boot backend on AWS Elastic Beanstalk.

## 📋 Prerequisites

### Required Tools
- **Java 17+**: `java -version`
- **Maven**: included via `./mvnw`
- **AWS CLI** (optional for CLI deployment)
- **AWS account** with Elastic Beanstalk, Secrets Manager, and Aurora/RDS access

## 🎯 Deployment methods

### Method 1: Build package and upload in the EB console

```bash
cd server
./build-and-deploy.sh
```

Upload:

```bash
deploy/deploy.zip
```

### Method 2: Deploy with AWS CLI

```bash
cd server
./deploy-aws-cli.sh [environment-name]
```

## 🔧 Elastic Beanstalk environment contract

Set these environment properties in the EB console:

```bash
SPRING_PROFILES_ACTIVE=production
PORT=5000

AWS_SECRET_NAME=nordicsoft/prod/db-password
AWS_REGION=eu-north-1
AWS_SECRET_REQUIRED=true

CORS_ALLOWED_ORIGINS=http://localhost:5173,https://your-frontend-domain

JPA_DDL_AUTO=validate
JPA_SHOW_SQL=false
LOG_LEVEL=INFO
SPRING_LOG_LEVEL=INFO
```

### Optional fallback values during troubleshooting

```bash
RDS_HOSTNAME=db-lab9.cluster-cva0y8g26zp5.eu-north-1.rds.amazonaws.com
RDS_PORT=5432
RDS_DB_NAME=your-db-name
RDS_USERNAME=your-username
RDS_PASSWORD=your-password
```

## 🔐 Secrets Manager

The secret referenced by `AWS_SECRET_NAME` should contain:

```json
{
  "username": "your-username",
  "password": "your-password",
  "dbname": "your-db-name",
  "engine": "postgres",
  "host": "<your-db-name>.cluster-<account-id>.<region>.rds.amazonaws.com",
  "port": "5432"
}
```

Elastic Beanstalk instances must have permission to read that secret.

## 🏥 Health checks

Elastic Beanstalk uses:
- `/api/health`
- `/api/ping`

## 🚨 Troubleshooting

### `/api/customers` returns 503
- Verify `AWS_SECRET_NAME` and `AWS_REGION` are present in EB environment properties
- Verify the secret JSON includes `host`, `port`, `username`, `password`, and `dbname`
- Verify the Aurora/RDS security group allows PostgreSQL from the EB instance security group
- Verify `CORS_ALLOWED_ORIGINS` is a real frontend URL list, not a filesystem path

### App starts but can’t connect to DB
- Check `web.stdout.log` for `CannotGetJdbcConnectionException`
- Confirm the secret host uses the Aurora writer endpoint
- Temporarily align `RDS_*` fallback values with the secret to remove ambiguity

## ✅ Smoke test

```bash
curl http://your-app-url.elasticbeanstalk.com/api/health
curl http://your-app-url.elasticbeanstalk.com/api/customers
```
