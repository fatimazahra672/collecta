#!/bin/sh
# Exécuté une seule fois, à la première création du volume.
set -e
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" <<SQL
CREATE USER collections_user WITH PASSWORD '$COLLECTIONS_DB_PASSWORD';
CREATE DATABASE collections_db OWNER collections_user;
CREATE USER items_user WITH PASSWORD '$ITEMS_DB_PASSWORD';
CREATE DATABASE items_db OWNER items_user;
SQL
