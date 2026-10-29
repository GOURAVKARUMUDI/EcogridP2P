-- =========================================================================
-- Creates one logical PostgreSQL database per microservice, preserving
-- schema/service isolation even though all four run against a single
-- PostgreSQL container for this academic deployment. Executed automatically
-- by the official postgres image on first container startup (files in
-- /docker-entrypoint-initdb.d/ run once, against a fresh data volume).
-- =========================================================================
CREATE DATABASE ecogrid_prosumer;
CREATE DATABASE ecogrid_telemetry;
CREATE DATABASE ecogrid_matching;
CREATE DATABASE ecogrid_settlement;
