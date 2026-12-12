variable "subscription_id" {
  description = "Identifiant de l'abonnement Azure (az account show --query id -o tsv)."
  type        = string
}

variable "location" {
  description = "Région Azure. Avec l'essai gratuit, seule swedencentral avait des machines disponibles (francecentral : SkuNotAvailable)."
  type        = string
  default     = "swedencentral"
}

variable "vm_size" {
  description = "Taille de la machine : Standard_D2s_v5 = 2 vCPU / 8 Go, CPU non partagé. Standard_B2ms était indisponible."
  type        = string
  default     = "Standard_D2s_v5"
}

variable "admin_username" {
  description = "Utilisateur Linux créé sur la machine."
  type        = string
  default     = "azureuser"
}

variable "ssh_public_key" {
  description = "Contenu de VOTRE clé publique SSH (fichier .pub). Ce n'est pas un secret."
  type        = string
}

variable "ssh_allowed_cidrs" {
  description = "Adresses autorisées à se connecter en SSH, ex. [\"41.x.x.x/32\"] (votre IP publique)."
  type        = list(string)

  validation {
    condition     = length(var.ssh_allowed_cidrs) > 0 && !contains(var.ssh_allowed_cidrs, "*") && !contains(var.ssh_allowed_cidrs, "0.0.0.0/0")
    error_message = "Indiquez au moins une adresse précise (x.x.x.x/32) ; SSH ouvert à tout Internet est refusé."
  }
}

variable "grafana_allowed_cidrs" {
  description = "Qui peut atteindre Grafana (port 3000, protégé par mot de passe). \"*\" = tout Internet."
  type        = list(string)
  default     = ["*"]
}

variable "dns_prefix" {
  description = "Préfixe du nom DNS public gratuit <prefixe>-xxxxx.<region>.cloudapp.azure.com."
  type        = string
  default     = "aquasol"
}

variable "os_disk_size_gb" {
  type    = number
  default = 64
}
