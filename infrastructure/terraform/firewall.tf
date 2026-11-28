# Strict least-privilege firewall rules:
# - Public internet may ONLY reach TCP 80 (HTTP / ACME challenge / redirect) and TCP 443 (HTTPS).
# - SSH (TCP 22) is restricted to Google Identity-Aware Proxy (35.235.240.0/20) by default.
# - PostgreSQL (5432), Eureka (8761), Config Server (8888), and microservices (8080-8084)
#   are NEVER exposed outside the internal Docker bridge network.

resource "google_compute_firewall" "allow_web" {
  name    = "${var.project_name}-allow-http-https"
  network = google_compute_network.vpc.name

  allow {
    protocol = "tcp"
    ports    = ["80", "443"]
  }

  source_ranges = ["0.0.0.0/0"]
  target_tags   = ["ecogrid-web"]
}

resource "google_compute_firewall" "allow_iap_ssh" {
  name    = "${var.project_name}-allow-iap-ssh"
  network = google_compute_network.vpc.name

  allow {
    protocol = "tcp"
    ports    = ["22"]
  }

  source_ranges = var.ssh_source_ranges
  target_tags   = ["ecogrid-web"]
}
