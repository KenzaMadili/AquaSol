# Cree les donnees de demonstration via l'API Gateway : un compte agriculteur, une ferme, deux parcelles,
# une culture, et rattache la cuve simulee a la ferme. Le script peut etre relance : ce qui existe deja est garde.
# Usage : .\scripts\seed-demo.ps1   (tous les services doivent tourner, voir start-all.ps1)
# Les mots de passe sont demandes au clavier et ne s'affichent jamais.

param(
    [string]$Gateway = "http://localhost:8080",                  # adresse du gateway
    [string]$AdminEmail = "admin@aquasol.com",                   # compte admin cree au demarrage du user-service
    [string]$FarmerEmail = "farmer@aquasol.com"                  # compte agriculteur de demo
)
$ErrorActionPreference = "Stop"                                  # arrete le script a la premiere erreur

function Read-Secret([string]$prompt) {                          # lit un mot de passe sans l'afficher
    $secure = Read-Host -Prompt $prompt -AsSecureString
    return [System.Net.NetworkCredential]::new("", $secure).Password
}

function Invoke-Api([string]$method, [string]$path, $body, [string]$token) {   # appel JSON au gateway
    $headers = @{}
    if ($token) { $headers["Authorization"] = "Bearer $token" }  # ajoute le JWT si on en a un
    $json = if ($null -ne $body) { $body | ConvertTo-Json -Depth 5 } else { $null }
    return Invoke-RestMethod -Method $method -Uri "$Gateway/api$path" -Headers $headers `
        -ContentType "application/json; charset=utf-8" -Body $json
}

function Get-Status($errorRecord) {                              # code HTTP d'une erreur Invoke-RestMethod
    try { return [int]$errorRecord.Exception.Response.StatusCode } catch { return 0 }
}

# 1. Connexion administrateur
$adminPassword = Read-Secret "Mot de passe de $AdminEmail"
$admin = Invoke-Api POST "/auth/login" @{ email = $AdminEmail; password = $adminPassword } $null
Write-Host "Connecte en administrateur." -ForegroundColor Green

# 2. Compte agriculteur (ignore s'il existe deja : 409)
$farmerPassword = Read-Secret "Mot de passe a donner a $FarmerEmail (8 caracteres minimum)"
try {
    Invoke-Api POST "/users" @{ email = $FarmerEmail; password = $farmerPassword; firstName = "Demo"; lastName = "Farmer"; role = "AGRICULTEUR" } $admin.token | Out-Null
    Write-Host "Compte agriculteur cree : $FarmerEmail" -ForegroundColor Green
} catch {
    if ((Get-Status $_) -eq 409) { Write-Host "Le compte $FarmerEmail existe deja : on le garde." }
    else { throw }
}

# 3. Connexion agriculteur
$farmer = Invoke-Api POST "/auth/login" @{ email = $FarmerEmail; password = $farmerPassword } $null
$token = $farmer.token

# 4. Ferme de demo (reutilisee si elle existe)
$farmName = "Ferme Demo Marrakech"
$farm = @(Invoke-Api GET "/farms" $null $token) | Where-Object { $_.name -eq $farmName } | Select-Object -First 1
if (-not $farm) {
    $farm = Invoke-Api POST "/farms" @{ name = $farmName; location = "Marrakech"; areaHectares = 2 } $token
    Write-Host "Ferme creee : $farmName (id $($farm.id))" -ForegroundColor Green
} else { Write-Host "Ferme existante : $farmName (id $($farm.id))" }

# 5. Parcelles et culture
$existing = @(Invoke-Api GET "/farms/$($farm.id)/parcels" $null $token)
# Deux cultures aux besoins differents : la tomate (seuil 35 %) et l'olivier (seuil 20 %).
# Petites parcelles (200 et 300 m2) : leurs besoins tiennent dans la cuve de 10 000 L avec une pompe de 10 L/min.
foreach ($p in @(@{ name = "Parcelle Nord"; area = 0.02; crop = "Tomate" }, @{ name = "Parcelle Sud"; area = 0.03; crop = "Olivier" })) {
    $parcel = $existing | Where-Object { $_.name -eq $p.name } | Select-Object -First 1
    if (-not $parcel) {
        $parcel = Invoke-Api POST "/farms/$($farm.id)/parcels" @{ name = $p.name; location = "Marrakech"; areaHectares = $p.area } $token
        Write-Host "Parcelle creee : $($p.name) (id $($parcel.id))" -ForegroundColor Green
    }
    if ($p.crop) {
        try {
            Invoke-Api POST "/farms/$($farm.id)/parcels/$($parcel.id)/crops" @{
                cropName = $p.crop; plantingDate = (Get-Date).AddDays(-30).ToString("yyyy-MM-dd")
                expectedHarvestDate = (Get-Date).AddDays(60).ToString("yyyy-MM-dd")
            } $token | Out-Null
            Write-Host "Culture ajoutee : $($p.crop) sur $($p.name)" -ForegroundColor Green
        } catch { Write-Host "Culture deja presente sur $($p.name) : on la garde." }
    }
}

# 6. Cuve simulee rattachee a la ferme (le simulateur doit avoir envoye au moins une mesure)
try {
    $level = Invoke-Api GET "/water/level" $null $token
    try {
        Invoke-Api PUT "/water/reservoirs/$($level.tankId)/association" @{ farmId = $farm.id } $token | Out-Null
        Invoke-Api PUT "/water/reservoirs/$($level.tankId)/configuration" @{ capacityLiters = 10000; safetyReserveLiters = 1000 } $token | Out-Null
        Write-Host "Cuve $($level.tankId) rattachee a la ferme (10 000 L, reserve 1 000 L)." -ForegroundColor Green
    } catch {
        if ((Get-Status $_) -eq 409) { Write-Host "La cuve est deja rattachee." } else { throw }
    }
} catch {
    Write-Warning "Cuve non rattachee : aucune mesure d'eau pour l'instant (le simulateur tourne-t-il ?). Relancez le script dans une minute."
}

Write-Host ""
Write-Host "Donnees de demo pretes. Connectez-vous avec $FarmerEmail." -ForegroundColor Green
Write-Host "Pensez a mettre SOLAR_FARM_ID=$($farm.id) dans simulation-service\.env pour que les panneaux appartiennent a cette ferme."
