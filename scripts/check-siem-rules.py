#!/usr/bin/env python3
"""Verifie que Loki comprend chaque regle de monitoring/loki/rules/*.yaml.
Usage (sur la machine, dans /opt/aquasol) : python3 scripts/check-siem-rules.py
Chaque expression est envoyee a Loki : OK = syntaxe valide, ERREUR = message de Loki."""
import glob, json, sys, urllib.error, urllib.parse, urllib.request
import yaml

LOKI = "http://localhost:3100"
erreurs = 0
for fichier in sorted(glob.glob("monitoring/loki/rules/*.yaml")):
    data = yaml.safe_load(open(fichier, encoding="utf-8"))
    for groupe in data.get("groups", []):
        for regle in groupe.get("rules", []):
            nom = regle.get("alert") or regle.get("record")
            url = LOKI + "/loki/api/v1/query?" + urllib.parse.urlencode({"query": regle["expr"], "limit": 1})
            try:
                with urllib.request.urlopen(url, timeout=30) as r:
                    json.load(r)
                print(f"OK      {nom}")
            except urllib.error.HTTPError as e:
                erreurs += 1
                print(f"ERREUR  {nom} : {e.read().decode()[:400]}")
            except Exception as e:
                erreurs += 1
                print(f"ERREUR  {nom} : {e}")
print("\nTOUT EST VALIDE" if erreurs == 0 else f"\n{erreurs} REGLE(S) EN ERREUR")
sys.exit(1 if erreurs else 0)
