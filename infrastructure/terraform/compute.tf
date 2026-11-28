resource "google_compute_instance" "ecogrid_vm" {
  name         = "${var.project_name}-vm"
  machine_type = var.machine_type
  zone         = var.zone
  tags         = ["ecogrid-web"]

  boot_disk {
    auto_delete = true
    initialize_params {
      image = "ubuntu-os-cloud/ubuntu-2404-lts-amd64"
      size  = var.boot_disk_size_gb
      type  = "pd-balanced"
    }
  }

  network_interface {
    subnetwork = google_compute_subnetwork.public.id
    access_config {
      nat_ip       = google_compute_address.static_ip.address
      network_tier = "PREMIUM"
    }
  }

  shielded_instance_config {
    enable_secure_boot          = true
    enable_vtpm                 = true
    enable_integrity_monitoring = true
  }

  metadata = {
    enable-oslogin = "TRUE"
    startup-script = templatefile("${path.module}/startup_script.sh.tpl", {
      git_repo_url = var.git_repo_url
      git_branch   = var.git_branch
    })
  }

  labels = {
    project     = "ecogrid-p2p"
    environment = "prod"
    managed-by  = "terraform"
    phase       = "phase-3"
  }

  allow_stopping_for_update = true
  depends_on                = [google_project_service.compute, google_project_service.iap]
}
