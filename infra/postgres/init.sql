-- Runs once, on the first start of an empty Postgres volume.
-- One database per service: no service can join across another service's tables.
create database orderdb;
create database inventorydb;
create database paymentdb;
