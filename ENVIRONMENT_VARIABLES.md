# Environment Variables Reference Guide

## 🌍 Required Environment Variables for AWS Deployment

Use this Elastic Beanstalk contract as the source of truth for production:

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

## 🔐 Secrets Manager secret shape

The secret referenced by `AWS_SECRET_NAME` should contain database credentials like this:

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

## Optional RDS fallback variables

These are optional during troubleshooting. Keep them aligned with the secret if you use them:

```bash
RDS_HOSTNAME=rds-endpoint
RDS_PORT=5432
RDS_DB_NAME=your-db-name
RDS_USERNAME=your-username
RDS_PASSWORD=your-password
```

## 🏠 Local Development Environment Variables

```bash
DB_HOST=localhost
DB_PORT=5432
RDS_DB_NAME=your-db-name
RDS_USERNAME=your-username
RDS_PASSWORD=your-password

PORT=8080
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:5174
JPA_DDL_AUTO=create-drop
JPA_SHOW_SQL=true
LOG_LEVEL=DEBUG
SPRING_LOG_LEVEL=INFO
AWS_SECRET_REQUIRED=false
```

## 🔧 Setting Environment Variables

### AWS Elastic Beanstalk Console
1. Go to your EB environment
2. Configuration → Environment properties
3. Add the production variables shown above
4. Remove stale or conflicting keys such as `RDS_CREDENTIALS` or unrelated build tool variables

### AWS CLI
```bash
aws elasticbeanstalk update-environment \
  --environment-name customer-management-api-env \
  --option-settings \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=SPRING_PROFILES_ACTIVE,Value=production \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=PORT,Value=5000 \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=AWS_SECRET_NAME,Value=nordicsoft/prod/db-password \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=AWS_REGION,Value=eu-north-1 \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=AWS_SECRET_REQUIRED,Value=true \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=CORS_ALLOWED_ORIGINS,Value=http://localhost:5173,https://your-frontend-domain \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=JPA_DDL_AUTO,Value=validate \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=JPA_SHOW_SQL,Value=false \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=LOG_LEVEL,Value=INFO \
  Namespace=aws:elasticbeanstalk:application:environment,OptionName=SPRING_LOG_LEVEL,Value=INFO
```

## 🔄 Runtime precedence used by this app

The application resolves datasource configuration in this order:
1. AWS Secrets Manager secret referenced by `AWS_SECRET_NAME`
2. Explicit `SPRING_DATASOURCE_*` values
3. `RDS_*` fallback values
4. `DB_*` local fallback values
5. Local defaults in `application.properties`

## 🧪 Quick verification

```bash
curl http://localhost:5000/api/health
curl http://localhost:5000/api/customers
```

## 🔒 Security best practices

1. Never commit credentials to version control
2. Prefer Secrets Manager in production
3. Keep `AWS_SECRET_REQUIRED=true` in Elastic Beanstalk
4. Limit `CORS_ALLOWED_ORIGINS` to known frontend domains
5. Remove stale environment variables that can cause drift
