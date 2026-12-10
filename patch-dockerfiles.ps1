# Ajoute la mise a jour des paquets du systeme dans l'etape finale de chaque Dockerfile Java.
# A lancer depuis la racine du depot : powershell -ExecutionPolicy Bypass -File .\patch-dockerfiles.ps1
$utf8 = New-Object System.Text.UTF8Encoding $false
$ligne = 'RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*'
$compte = 0
foreach ($dossier in Get-ChildItem -Directory) {
    $f = Join-Path $dossier.FullName 'Dockerfile'
    if (-not (Test-Path $f)) { continue }
    $c = [System.IO.File]::ReadAllText($f)
    if ($c -match 'FROM eclipse-temurin:\d+-jre' -and $c -notmatch 'apt-get upgrade') {
        $c = $c -replace '(FROM eclipse-temurin:\d+-jre\r?\n)', ('${1}' + $ligne + "`n")
        [System.IO.File]::WriteAllText($f, $c, $utf8)
        Write-Host "modifie : $f"
        $compte++
    }
}
Write-Host "$compte Dockerfile(s) modifie(s)."
