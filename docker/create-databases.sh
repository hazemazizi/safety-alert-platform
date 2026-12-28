#!/bin/sh
# Runs once, when the database volume is empty. One database and one login per service:
# no service can read another's data.
set -e
for service in user alert analytics; do
    psql -v ON_ERROR_STOP=1 -U postgres -v password="$SERVICE_DB_PASSWORD" <<SQL
CREATE ROLE ${service}_service LOGIN PASSWORD :'password';
CREATE DATABASE ${service}_db OWNER ${service}_service;
REVOKE CONNECT ON DATABASE ${service}_db FROM PUBLIC;
SQL
done
