#!/usr/bin/env python3
"""
EcoGrid P2P — Repeatable PostgreSQL Connectivity & Multi-Cluster Diagnostic.

Detects all running PostgreSQL clusters on localhost (5432, 5433, 5434),
executes the canonical DB identity query on each, counts active JDBC
connections from Spring Boot microservices, compares ecogrid_p2p table parity,
and flags split-brain / multi-cluster inspection mismatches without exposing
any passwords or secrets.

Usage:
    python3 scripts/db_connectivity_diagnostic.py
"""
import os
import subprocess
import sys

PG_HOST = os.environ.get("DB_HOST", "localhost")
PG_USER = os.environ.get("DB_USERNAME", "postgres")
PG_PASS = os.environ.get("DB_PASSWORD", "root")
PG_DB = os.environ.get("DB_NAME", "ecogrid_p2p")
CANDIDATE_PORTS = [5432, 5433, 5434]
EXPECTED_TABLES = [
    "prosumers", "audit_logs", "telemetry", "energy_listings",
    "trades", "settlements", "wallets", "wallet_transactions", "settlement_outbox",
]


def psql(port, dbname, sql):
    env = os.environ.copy()
    env["PGPASSWORD"] = PG_PASS
    proc = subprocess.run(
        ["psql", "-h", PG_HOST, "-p", str(port), "-U", PG_USER, "-d", dbname, "-t", "-A", "-F", "|", "-c", sql],
        env=env, capture_output=True, text=True, timeout=5,
    )
    if proc.returncode != 0:
        return None, proc.stderr.strip()
    return proc.stdout.strip(), ""


def main():
    print("=== EcoGrid P2P PostgreSQL Connectivity Diagnostic ===\n")
    active_clusters = []
    ecogrid_clusters = []

    for port in CANDIDATE_PORTS:
        out, err = psql(
            port, "postgres",
            "SELECT current_database(), current_schema(), current_user, "
            "COALESCE(inet_server_addr()::text, 'local'), inet_server_port(), pg_backend_pid(), "
            "split_part(version(), ' on ', 1);"
        )
        if out is None:
            continue
        parts = out.split("|")
        active_clusters.append((port, parts))
        print(f"[CLUSTER] localhost:{port} -> {parts[6]} (user={parts[2]}, addr={parts[3]}, pid={parts[5]})")

        id_out, id_err = psql(
            port, PG_DB,
            "SELECT current_database(), current_schema(), current_user, "
            "COALESCE(inet_server_addr()::text, 'local'), inet_server_port(), pg_backend_pid();"
        )
        if id_out is None:
            print(f"          Database '{PG_DB}': NOT PRESENT ({id_err.splitlines()[0] if id_err else 'unavailable'})\n")
            continue

        jdbc_cnt, _ = psql(port, PG_DB, "SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND application_name LIKE '%JDBC%';")
        tables_out, _ = psql(port, PG_DB, "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' ORDER BY table_name;")
        tables = set(tables_out.splitlines()) if tables_out else set()
        missing = sorted(set(EXPECTED_TABLES) - tables)
        pro_cnt, _ = psql(port, PG_DB, "SELECT count(*) || ' (latest: ' || COALESCE(max(created_at)::text, 'none') || ')' FROM prosumers;")
        ecogrid_clusters.append((port, int(jdbc_cnt or 0), len(tables), missing, pro_cnt))

        print(f"          Identity: {id_out}")
        print(f"          Active JDBC microservice connections: {jdbc_cnt}")
        print(f"          Public tables ({len(tables)}): {sorted(tables)}")
        print(f"          Missing expected tables: {missing if missing else 'None'}")
        print(f"          prosumers rows: {pro_cnt}\n")

    if len(ecogrid_clusters) > 1:
        print("[WARNING] MULTIPLE POSTGRESQL CLUSTERS CONTAIN DATABASE 'ecogrid_p2p'!")
        for port, jdbc_cnt, _, missing, pro_cnt in ecogrid_clusters:
            role = "ACTIVE APP TARGET" if jdbc_cnt > 0 else "STALE / UNUSED BY APPS"
            print(f"  - Port {port}: {role} (JDBC conns={jdbc_cnt}, prosumers={pro_cnt}, missing_tables={missing})")
        print("\nEnsure your SQL client (pgAdmin, DBeaver, DataGrip, psql) is connected to the ACTIVE APP TARGET port above.")
    elif len(ecogrid_clusters) == 1:
        port, jdbc_cnt, _, missing, _ = ecogrid_clusters[0]
        print(f"[OK] Single '{PG_DB}' cluster detected on port {port} (JDBC connections={jdbc_cnt}, missing_tables={missing}).")
    else:
        print(f"[ERROR] No reachable PostgreSQL cluster contains database '{PG_DB}'.")
        return 1

    return 0


if __name__ == "__main__":
    sys.exit(main())
