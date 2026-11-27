#!/bin/sh
# Exécuté une seule fois, à la première création du volume.
set -e
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" <<SQL
CREATE USER auth_user WITH PASSWORD '$AUTH_DB_PASSWORD';
CREATE DATABASE auth_db OWNER auth_user;
CREATE USER users_user WITH PASSWORD '$USERS_DB_PASSWORD';
CREATE DATABASE users_db OWNER users_user;
CREATE USER collections_user WITH PASSWORD '$COLLECTIONS_DB_PASSWORD';
CREATE DATABASE collections_db OWNER collections_user;
CREATE USER items_user WITH PASSWORD '$ITEMS_DB_PASSWORD';
CREATE DATABASE items_db OWNER items_user;
CREATE USER media_user WITH PASSWORD '$MEDIA_DB_PASSWORD';
CREATE DATABASE media_db OWNER media_user;
CREATE USER insights_user WITH PASSWORD '$INSIGHTS_DB_PASSWORD';
CREATE DATABASE insights_db OWNER insights_user;
SQL
