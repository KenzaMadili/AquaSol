# Déploiement Azure avec Terraform

Crée une machine Ubuntu 24.04 (2 vCPU / 8 Go) avec Docker, une IP publique fixe + nom DNS, et un pare-feu :
80 (site) et 3000 (Grafana) ouverts, 22 (SSH) limité à votre IP.

## Utilisation (Azure Cloud Shell, Bash : Terraform et az y sont déjà installés)
```
unzip terraform-azure.zip && cd terraform/azure
cp terraform.tfvars.example terraform.tfvars   # puis remplir : subscription_id, ssh_public_key, ssh_allowed_cidrs
terraform init && terraform validate && terraform plan
terraform apply
```
`terraform.tfvars` ne doit jamais être commité (il est dans `.gitignore`).

## Ce qui est arrivé pendant le déploiement (à savoir si on recommence)
| Symptôme | Cause | Solution |
|---|---|---|
| `SkuNotAvailable` sur `Standard_B2ms` en `francecentral` | capacités limitées sur l'essai gratuit | région `swedencentral` + `Standard_D2s_v5` (valeurs par défaut) |
| `SecurityRuleParameterContainsUnsupportedValue ... '*'` | `*` interdit dans la liste `source_address_prefixes` | champ `source_address_prefix` utilisé pour `*` (corrigé dans `main.tf`) |
| `Provider produced inconsistent result ... Root object was present, but now absent` | défaut du fournisseur azurerm : la ressource existe mais n'est pas enregistrée | `terraform import <ressource> <id Azure>` puis `terraform plan` |
| Le plan veut remplacer la VM après un import | Azure ne renvoie pas `custom_data` | `lifecycle { ignore_changes = [custom_data] }` (présent dans `main.tf`) |

## Après le déploiement
Voir `docs/deploiement-prod.md` : envoi des fichiers Compose, création du `.env` **sur la machine**, `docker login ghcr.io`, `docker compose up -d`, `scripts/smoke-test.sh`.

## Arrêt et suppression
- Économiser le crédit : portail Azure, **Virtual machines → Stop** (libère la machine ; l'IP et les données sont conservées).
- Tout supprimer après la soutenance : `terraform destroy` (supprime aussi les données).
