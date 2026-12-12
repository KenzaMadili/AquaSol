# Simule de fausses attaques CONTRE VOTRE PROPRE SITE pour verifier que les alertes arrivent sur Discord.
# A lancer depuis votre PC (PowerShell). Ne l'utilisez jamais sur un site qui n'est pas le votre.
param([string]$Site = "http://aquasol-wst1a.swedencentral.cloudapp.azure.com")

function Appel([string]$method, [string]$url, [string]$body, [hashtable]$headers = @{}) {
    $p = @{ UseBasicParsing = $true; Method = $method; Uri = $url; Headers = $headers }
    if ($body) { $p.ContentType = "application/json"; $p.Body = $body }   # un GET ne doit pas avoir de corps
    try {
        $r = Invoke-WebRequest @p
        return [int]$r.StatusCode
    } catch {
        try { return [int]$_.Exception.Response.StatusCode } catch { return 0 }
    }
}

Write-Host "1/4 : 8 mauvaises connexions (regle BruteForceConnexion, seuil 5)"
1..8 | ForEach-Object {
    $code = Appel "POST" "$Site/api/auth/login" '{"email":"test@exemple.com","password":"mauvais-mot-de-passe"}'
    Write-Host "   essai $_ -> HTTP $code"
}

Write-Host "2/4 : 6 requetes avec des motifs d'attaque (regle RequeteMalveillanteDetectee)"
$urls = @("/.env", "/?file=/etc/passwd", "/?id=1%20union%20select%20password%20from%20users",
          "/?q=%3Cscript%3Ealert(1)%3C/script%3E", "/wp-login.php", "/phpmyadmin/")
foreach ($u in $urls) {
    $code = Appel "GET" "$Site$u" $null
    Write-Host "   $u -> HTTP $code"
}

Write-Host "3/4 : 50 requetes sur des chemins d'API inconnus (regle ScanOuFuzzingDetecte, seuil 40)"
1..50 | ForEach-Object { Appel "GET" "$Site/api/chemin-inconnu-$_" $null | Out-Null }
Write-Host "   termine"

Write-Host "4/4 : 35 requetes avec un faux jeton JWT (regle JetonsRefusesParLaGateway, seuil 30)"
1..35 | ForEach-Object { Appel "GET" "$Site/api/farms" $null @{ Authorization = "Bearer faux.jeton.invalide" } | Out-Null }
Write-Host "   termine"

Write-Host ""
Write-Host "Attendez 2 a 3 minutes : doivent arriver sur Discord et le tableau de bord Grafana doit se remplir." -ForegroundColor Green
