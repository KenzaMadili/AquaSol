# Cree les fichiers .env manquants de tous les services, sans jamais afficher les secrets.
# - un seul JWT_SECRET aleatoire, identique partout (obligatoire : chaque service verifie le meme jeton) ;
# - un mot de passe de base de donnees aleatoire par service ;
# - l'utilisateur RabbitMQ repris du .env du simulation-service ;
# - la cle WeatherAPI demandee au clavier (masquee).
# Un .env deja present n'est JAMAIS modifie. Les .env sont ignores par Git.
# Usage (depuis la racine) : .\scripts\create-env.ps1
# Attention : de nouveaux mots de passe de base ne marchent qu'avec des bases neuves (stop-all.ps1 -ResetData).

$ErrorActionPreference = "Stop"                                  # arrete le script a la premiere erreur
$root = Split-Path -Parent $PSScriptRoot                         # racine du projet

function New-Secret([int]$length) {                              # chaine aleatoire (generateur cryptographique)
    $chars = [char[]]"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    $bytes = New-Object byte[] $length
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return -join ($bytes | ForEach-Object { $chars[$_ % $chars.Length] })
}

function Read-EnvValue([string]$file, [string]$name) {           # lit une valeur dans un .env existant
    if (-not (Test-Path $file)) { return $null }
    $line = Get-Content $file | Where-Object { $_ -match "^\s*$name\s*=" } | Select-Object -First 1
    if ($line) { return ($line -split "=", 2)[1].Trim() } else { return $null }
}

# RabbitMQ : le meme utilisateur que le simulateur (celui qui cree le broker)
$simEnv = Join-Path $root "simulation-service\.env"
$rabbitUser = Read-EnvValue $simEnv "RABBITMQ_USER"
$rabbitPassword = Read-EnvValue $simEnv "RABBITMQ_PASSWORD"
if (-not $rabbitUser -or -not $rabbitPassword) { throw "RABBITMQ_USER / RABBITMQ_PASSWORD introuvables dans simulation-service\.env" }

$jwtSecret = New-Secret 64                                       # 64 caracteres : au-dela des 32 octets exiges
$rabbit = @("RABBITMQ_USER=$rabbitUser", "RABBITMQ_PASSWORD=$rabbitPassword")

# Contenu de chaque .env (les autres variables ont une valeur par defaut dans les docker-compose)
$files = [ordered]@{
    "user-service"         = @("DB_PASSWORD=$(New-Secret 24)", "JWT_SECRET=$jwtSecret")
    "farm-service"         = @("DB_PASSWORD=$(New-Secret 24)", "JWT_SECRET=$jwtSecret") + $rabbit
    "water-service"        = @("DB_PASSWORD=$(New-Secret 24)", "JWT_SECRET=$jwtSecret") + $rabbit
    "solar-service"        = @("DB_PASSWORD=$(New-Secret 24)", "JWT_SECRET=$jwtSecret") + $rabbit
    "notification-service" = @("DB_PASSWORD=$(New-Secret 24)", "JWT_SECRET=$jwtSecret") + $rabbit
    "irrigation-service"   = @("DB_PASSWORD=$(New-Secret 24)", "JWT_SECRET=$jwtSecret") + $rabbit
    "dashboard-service"    = @("JWT_SECRET=$jwtSecret")
    "api-gateway"          = @("JWT_SECRET=$jwtSecret")
}

$userEnv = Join-Path $root "user-service\.env"
if (-not (Test-Path $userEnv)) {                                 # mot de passe du premier admin, choisi par vous
    do {
        $secure = Read-Host -Prompt "Mot de passe du compte admin@aquasol.com a creer (8 caracteres min.), saisie masquee" -AsSecureString
        $adminPassword = [System.Net.NetworkCredential]::new("", $secure).Password
    } while ($adminPassword.Length -lt 8)
    $files["user-service"] = $files["user-service"] + @("ADMIN_PASSWORD=$adminPassword")
}

$weatherEnv = Join-Path $root "weather-service\.env"
if (-not (Test-Path $weatherEnv)) {                              # la cle meteo n'est demandee que si besoin
    $secure = Read-Host -Prompt "Cle WeatherAPI (weatherapi.com), saisie masquee" -AsSecureString
    $weatherKey = [System.Net.NetworkCredential]::new("", $secure).Password
    $files["weather-service"] = @("WEATHER_API_KEY=$weatherKey", "JWT_SECRET=$jwtSecret") + $rabbit
}

foreach ($service in $files.Keys) {
    $target = Join-Path $root "$service\.env"
    if (Test-Path $target) { Write-Host "$service : .env deja present, garde tel quel."; continue }
    $content = @("# Genere par scripts\create-env.ps1 - ne jamais commiter ce fichier") + $files[$service]
    [System.IO.File]::WriteAllLines($target, $content)            # ecrit le fichier (UTF-8 sans BOM)
    Write-Host "$service : .env cree." -ForegroundColor Green
}

$existingJwt = @($files.Keys | ForEach-Object { Read-EnvValue (Join-Path $root "$_\.env") "JWT_SECRET" } | Sort-Object -Unique)
if ($existingJwt.Count -gt 1) {                                  # un ancien .env avec un autre secret casserait la connexion
    Write-Warning "Les services n'ont pas tous le meme JWT_SECRET : supprimez les anciens .env concernes et relancez ce script."
}
Write-Host "Termine. Verifiez avec : git status --short  (aucun .env ne doit apparaitre)."
