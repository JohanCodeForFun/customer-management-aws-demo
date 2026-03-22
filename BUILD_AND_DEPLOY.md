# 🚀 Build and Deploy Guide - Customer Management Application

This guide shows the shortest reliable way to rebuild and package the Spring Boot application for AWS Elastic Beanstalk.

> **Preferred workflow:** let the checked-in scripts build and package the app for you.
>
> That avoids the most common Elastic Beanstalk mistakes:
>
> - missing `Procfile`
> - missing `.ebextensions/`
> - zipping the wrong folder level
> - uploading an old JAR by accident

## ✅ Fast rebuild flow

From the `server/` directory, use one of these:

```bash
./build-and-deploy.sh
```

Builds the JAR and creates the Elastic Beanstalk package at:

```bash
deploy/deploy.zip
```

If you already built the JAR and only want to rebuild the ZIP:

```bash
./build-and-deploy.sh --package-only
```

## 📦 What the script does

The script automatically:

1. builds `target/relational-data-access-complete-0.0.1-SNAPSHOT.jar`
2. creates a clean staging directory
3. copies these required deployment files into the ZIP root:
   - `Procfile`
   - `.ebextensions/app-config.config`
   - `relational-data-access-complete-0.0.1-SNAPSHOT.jar`
4. writes the final package to `server/deploy/deploy.zip`

## 🔍 Quick verification before upload

After the script finishes, verify the ZIP contents:

```bash
unzip -l deploy/deploy.zip
```

You should see these entries at the ZIP root:

```text
.ebextensions/
.ebextensions/app-config.config
Procfile
relational-data-access-complete-0.0.1-SNAPSHOT.jar
```

If you see `deploy/Procfile` or `server/deploy/...` inside the ZIP, the package is wrong.

## 🌐 Deploy options

### Option 1: Upload manually in Elastic Beanstalk

1. Run:

```bash
./build-and-deploy.sh
```

2. Upload this file in the EB console:

```bash
deploy/deploy.zip
```

### Option 2: Deploy with AWS CLI

If AWS CLI is configured, use:

```bash
./deploy-aws-cli.sh
```

That script now reuses the same package created by `./build-and-deploy.sh`, so both paths deploy the same ZIP structure.

## 🔐 Required AWS setup

Before deploying, make sure Elastic Beanstalk can read your database secret.

### Secrets Manager

Create a secret named `db-lab9` (or set `AWS_SECRET_NAME` to match) with JSON like:

```json
{
  "username": "postgres",
  "password": "<your-db-password>",
  "engine": "postgres",
  "host": "<your-rds-endpoint>",
  "port": "5432",
  "dbClusterIdentifier": "db-lab9"
}
```

If your DB name is not `db-lab9`, add `dbname` explicitly.

### IAM permissions

The Elastic Beanstalk EC2 instance profile needs:

- `secretsmanager:GetSecretValue`
- `kms:Decrypt` if the secret uses a customer-managed KMS key

## ⚙️ Elastic Beanstalk environment values

In the EB console, verify at least these environment properties:

```bash
SPRING_PROFILES_ACTIVE=production
PORT=5000
AWS_SECRET_NAME=db-lab9
AWS_REGION=eu-north-1
CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:5174,https://main.djuc4qsf6ddxg.amplifyapp.com
```

## 🧪 Post-deploy smoke tests

```bash
curl http://customer-management-api-env.eba-qt9mipk3.eu-north-1.elasticbeanstalk.com/api/health
curl http://customer-management-api-env.eba-qt9mipk3.eu-north-1.elasticbeanstalk.com/api/customers
```

## 🚨 Troubleshooting

### `eb-app.target` not found

This usually means Elastic Beanstalk did not recognize the uploaded bundle as a valid app package.

Fix it by rebuilding the package with the script instead of manually creating the ZIP:

```bash
./build-and-deploy.sh
unzip -l deploy/deploy.zip
```

Then confirm the ZIP root contains:

- `Procfile`
- `.ebextensions/app-config.config`
- `relational-data-access-complete-0.0.1-SNAPSHOT.jar`

### App starts with the default profile

If logs show the default profile instead of `production`, the deploy package is usually missing `Procfile` or `.ebextensions`.

Rebuild with:

```bash
./build-and-deploy.sh
```

### Secrets Manager access denied

If logs show `AccessDeniedException` for `GetSecretValue`, update the Elastic Beanstalk instance profile permissions.

## ✅ Success checklist

- [ ] `./build-and-deploy.sh` completes successfully
- [ ] `deploy/deploy.zip` exists
- [ ] `unzip -l deploy/deploy.zip` shows `Procfile`, `.ebextensions/`, and the JAR at ZIP root
- [ ] Elastic Beanstalk deployment completes successfully
- [ ] `/api/health` responds
- [ ] `/api/customers` responds

## Summary

To simplify the rebuild process, use this as the default path:

```bash
cd server
./build-and-deploy.sh
unzip -l deploy/deploy.zip
```

That gives you one repeatable package, one ZIP location, and fewer Elastic Beanstalk surprises.
