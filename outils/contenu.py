"""Lit outils/histoires/*.txt, vérifie chaque texte et écrit app/src/main/assets/histoires.json.

Un jour :
    # MM-JJ [lien vers la source de la première histoire]
    année|domaine|titre|texte            (cinq lignes ; un « ? » devant l'année = date à recouper)
    > année|domaine|lien|titre|texte     (trois ou quatre rebonds, qui partent de la première histoire)

Domaines : S société, Q vie quotidienne, A arts et lettres, C sciences, E exploration.
Liens : D conséquence directe, Y y contribue.
"""
import datetime, json, pathlib, re, sys

ICI = pathlib.Path(__file__).parent
DOM = {"S": "societe", "Q": "quotidien", "A": "arts", "C": "sciences", "E": "exploration"}
LIEN = {"D": "Conséquence directe", "Y": "Y contribue"}
MOIS = "janvier février mars avril mai juin juillet août septembre octobre novembre décembre".split()
nb = "\u00a0"

def typo(t):
    t = t.replace("'", "’").replace("« ", "«" + nb).replace(" »", nb + "»")
    for s in "?!:;": t = t.replace(" " + s, nb + s)
    return re.sub(r"(\d) (?=\w)", "\\1" + nb, t)

out, err, revoir = {}, [], 0
for f in sorted((ICI / "histoires").glob("*.txt")):
    jour = None
    for n, l in enumerate(f.read_text(encoding="utf-8").splitlines(), 1):
        ou = f"{f.name}, ligne {n}"
        if not l.strip(): continue
        try:
            if l.startswith("#"):
                m = l[1:].split(); jour = m[0]; mois, d = map(int, jour.split("-")); datetime.date(2028, mois, d)
                if jour in out: err.append(f"{ou} : le {jour} existe déjà")
                out[jour] = {"source": f"https://fr.wikipedia.org/wiki/{'1er' if d == 1 else d}_{MOIS[mois - 1]}", "lien": m[1] if len(m) > 1 else None, "histoires": [], "ricochet": []}
                continue
            rebond = l.startswith(">"); p = l.lstrip("> ").split("|")
            if p[0].startswith("?"): revoir += 1; p[0] = p[0][1:]
            o = {"an": int(p[0]), "dom": DOM[p[1]]}
            if rebond: o["lien"] = LIEN[p[2]]
            titre, texte = p[3:] if rebond else p[2:]
        except (ValueError, KeyError, IndexError, TypeError):
            err.append(f"{ou} : ligne mal écrite"); continue
        if len(titre) > 44: err.append(f"{ou} : titre trop long ({len(titre)})")
        if len(texte) > 130: err.append(f"{ou} : texte trop long ({len(texte)})")
        o["titre"], o["texte"] = typo(titre), typo(texte)
        out[jour]["ricochet" if rebond else "histoires"].append(o)
for j, v in out.items():
    if len(v["histoires"]) != 5 or len(v["ricochet"]) not in (3, 4): err.append(f"{j} : il faut 5 histoires et 3 ou 4 rebonds"); continue
    ans = [v["histoires"][0]["an"]] + [r["an"] for r in v["ricochet"]]
    if ans != sorted(ans): err.append(f"{j} : rebonds dans le désordre")
    if s := v.pop("lien"): v["histoires"][0]["source"] = s
if err: sys.exit("\n".join(err))
p = ICI.parent / "app/src/main/assets/histoires.json"
p.write_text(json.dumps(dict(sorted(out.items())), ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
print(len(out), "jours,", sum(len(v["histoires"]) for v in out.values()), "histoires,", sum(len(v["ricochet"]) for v in out.values()), "rebonds,", revoir, "dates à recouper")
