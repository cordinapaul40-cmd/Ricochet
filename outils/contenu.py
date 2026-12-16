"""Écrit app/src/main/assets/histoires.json et vérifie chaque texte."""
import json, pathlib, re, sys
S, Q, A, C, E = "societe", "quotidien", "arts", "sciences", "exploration"
D, Y = "Conséquence directe", "Y contribue"
J = {
"12-16": ([
 (1773, S, "Boston jette son thé à la mer", "Des colons balancent 342 caisses de thé dans le port. Ils refusent une taxe votée sans eux, à Londres."),
 (2004, Q, "Le viaduc de Millau ouvre", "Les premières voitures roulent à 270 mètres au-dessus du Tarn."),
 (1775, A, "Jane Austen vient au monde", "Son premier roman sortira sans son nom, signé « By a Lady »."),
 (2020, E, "Des morceaux de Lune atterrissent", "La capsule chinoise Chang'e 5 rapporte des échantillons lunaires sur Terre."),
 (1928, A, "Philip K. Dick naît à Chicago", "Blade Runner, Total Recall et Minority Report viendront de ses textes."),
], [(1776, S, D, "L'Amérique se déclare indépendante", "La guerre a commencé un an plus tôt. Il lui faut un allié puissant."),
 (1778, E, D, "La France entre en guerre", "Louis XVI aide les insurgés. La facture creuse la dette du royaume."),
 (1789, S, Y, "Le roi n'a plus d'argent", "Il réunit les états généraux pour lever l'impôt. La Révolution commence."),
 (1795, C, D, "La Révolution invente le mètre", "Une seule mesure pour tous. Elle est encore dans ton tiroir, sur ton mètre ruban.")]),
"12-17": ([
 (1903, C, "Les frères Wright décollent", "Le premier vol motorisé dure douze secondes et couvre 36 mètres."),
 (1813, Q, "Parmentier s'éteint", "Le pharmacien des armées a convaincu les Français de manger des pommes de terre."),
 (1989, A, "Les Simpson arrivent à la télé", "Le premier épisode diffusé par la Fox se passe à Noël."),
 (1946, S, "La météo passe à la télé", "Paul Douchy présente le premier bulletin de la télévision française."),
 (1980, A, "La Boum sort au cinéma", "Le film révèle une inconnue de 14 ans, Sophie Marceau."),
], [(1909, E, D, "Blériot traverse la Manche", "Il relie Calais à Douvres en une trentaine de minutes. L'avion ne connaît plus les frontières."),
 (1918, S, Y, "La guerre fabrique des avions par milliers", "À l'armistice, il reste des usines, des appareils et des pilotes sans emploi."),
 (1919, E, D, "Le courrier prend l'avion", "Latécoère relie Toulouse au Maroc avec d'anciens pilotes de guerre."),
 (1958, Q, Y, "L'Atlantique se traverse en jet", "Le Boeing 707 relie New York à Paris. Prendre l'avion devient une habitude.")]),
"12-18": ([
 (1865, S, "Les États-Unis abolissent l'esclavage", "Le 13e amendement entre officiellement dans la Constitution."),
 (1994, E, "La grotte Chauvet est découverte", "Trois spéléologues trouvent des fauves peints il y a plus de 30 000 ans."),
 (1892, A, "Casse-Noisette se danse enfin", "Le ballet de Tchaïkovski est créé à Saint-Pétersbourg. Il deviendra celui de Noël."),
 (1970, C, "Airbus est créé", "Français et Allemands s'allient pour concurrencer les avions américains."),
 (1944, Q, "Le Monde paraît", "Le premier numéro du journal sort dans Paris tout juste libéré."),
], [(1868, S, D, "Les anciens esclaves deviennent citoyens", "Le 14e amendement promet à tous la même protection de la loi."),
 (1896, S, Y, "La justice autorise la ségrégation", "La Cour suprême juge acceptable de séparer, pourvu que ce soit « égal »."),
 (1954, C, D, "La Cour change d'avis", "L'arrêt Brown s'appuie sur le 14e amendement pour interdire la ségrégation à l'école."),
 (1964, S, D, "Le Civil Rights Act est signé", "La loi interdit la ségrégation dans les lieux publics et à l'embauche.")]),
"12-19": ([
 (1843, A, "Dickens publie Un chant de Noël", "Le vieux Scrooge, avare et grincheux, change de vie en une nuit."),
 (1978, Q, "La France tombe en panne", "Une coupure géante prive d'électricité une grande partie du pays."),
 (1951, C, "Du gaz jaillit à Lacq", "Un gisement immense est découvert dans le Béarn."),
 (1965, S, "De Gaulle est réélu", "C'est la première élection présidentielle au suffrage universel direct de la Ve République."),
 (1915, A, "Édith Piaf naît à Paris", "La future « môme » s'appelle encore Édith Giovanna Gassion."),
], [(1848, A, Y, "La reine pose devant son sapin", "Un journal montre Victoria autour de l'arbre en famille. Les Britanniques l'imitent."),
 (1870, S, Y, "Noël devient férié aux États-Unis", "La fête de famille gagne l'Amérique, jusque dans la loi."),
 (1931, Q, Y, "Coca-Cola dessine son père Noël", "La marque n'invente pas le costume rouge, mais ses affiches l'installent partout."),
 (2026, Q, Y, "Ton réveillon", "Un sapin, un repas de famille, un bonhomme en rouge : tout vient en partie de là.")]),
"12-20": ([
 (1812, A, "Les frères Grimm publient leurs contes", "Blanche-Neige, Raiponce et Hansel et Gretel sont dans le premier volume."),
 (2011, E, "Deux planètes de la taille de la Terre", "Kepler-20e et Kepler-20f sont les premières de cette taille repérées hors du Système solaire."),
 (1848, S, "L'esclavage est aboli à La Réunion", "Le 20 décembre y est toujours un jour férié."),
 (1975, Q, "TF1 passe à la couleur", "La chaîne fête ça par un feu d'artifice tiré de la tour Eiffel."),
 (1590, C, "Ambroise Paré s'éteint", "Le chirurgien a remplacé l'huile bouillante par des soins plus doux."),
], [(1823, A, D, "Les contes passent en anglais", "La traduction, illustrée, vise directement les enfants."),
 (1893, A, D, "Hansel et Gretel devient un opéra", "Humperdinck en fait un succès qu'on joue encore à Noël."),
 (1937, A, D, "Disney anime Blanche-Neige", "C'est son premier long-métrage. Beaucoup lui prédisaient la ruine."),
 (1955, Q, Y, "Un château ouvre en Californie", "Les contes financent les films, et les films un parc : Disneyland.")]),
"12-21": ([
 (1968, E, "Apollo 8 part vers la Lune", "Pour la première fois, des humains quittent l'orbite terrestre."),
 (1937, A, "Blanche-Neige fait sa première", "Le premier long-métrage d'animation de Disney est projeté en Californie."),
 (1911, Q, "La bande à Bonnot braque en voiture", "C'est le premier braquage connu avec fuite en automobile."),
 (1823, C, "Jean-Henri Fabre vient au monde", "Il passera sa vie à observer les insectes, et à les raconter."),
 (1985, S, "Les Restos du Cœur ouvrent", "Un des premiers centres est inauguré à Gennevilliers, sur une idée de Coluche."),
], [(1970, S, Y, "Le premier Jour de la Terre", "La photo du lever de Terre prise par l'équipage a marqué les esprits."),
 (1972, S, Y, "L'écologie entre à l'ONU", "Stockholm accueille le premier grand sommet sur l'environnement."),
 (1987, C, Y, "Le monde protège l'ozone", "Le protocole de Montréal bannit peu à peu les gaz qui détruisent la couche d'ozone."),
 (2015, S, Y, "Paris signe pour le climat", "Presque tous les pays s'engagent à limiter le réchauffement.")]),
"12-22": ([
 (1895, C, "Röntgen photographie des os", "Il radiographie la main de sa femme, Anna Bertha. On voit même son alliance."),
 (1789, S, "La France se découpe en départements", "L'Assemblée décide de remplacer les vieilles provinces."),
 (1938, E, "Un poisson « disparu » refait surface", "Marjorie Courtenay-Latimer repère un cœlacanthe. On le croyait éteint depuis 66 millions d'années."),
 (1894, A, "Debussy surprend Paris", "Son Prélude à l'après-midi d'un faune est joué pour la première fois."),
 (1960, A, "Jean-Michel Basquiat naît à Brooklyn", "Il passera des murs de New York aux plus grands musées."),
], [(1896, C, D, "Becquerel découvre la radioactivité", "Il cherchait un lien avec les rayons X. Il trouve autre chose."),
 (1898, C, D, "Les Curie découvrent deux éléments", "Le polonium et le radium se cachaient dans un minerai, la pechblende."),
 (1953, C, Y, "L'ADN révèle sa forme", "Un cliché aux rayons X de l'équipe de Rosalind Franklin met sur la piste de la double hélice."),
 (1971, Q, D, "Le premier scanner médical", "Des rayons X et un ordinateur : on voit l'intérieur du corps en tranches.")]),
"12-23": ([
 (1947, C, "Le transistor fait ses preuves", "Trois chercheurs des laboratoires Bell montrent leur invention à leurs chefs."),
 (1986, E, "Le tour du monde sans escale", "L'avion Voyager se pose après neuf jours de vol, sans ravitaillement."),
 (1790, A, "Champollion vient au monde", "Il déchiffrera les hiéroglyphes à 31 ans."),
 (1985, S, "Les époux deviennent égaux", "La loi donne enfin aux femmes le même pouvoir sur les biens du couple."),
 (1865, Q, "Quatre pays partagent leurs pièces", "France, Belgique, Suisse et Italie créent une union monétaire, bien avant l'euro."),
], [(1954, Q, D, "La radio tient dans la poche", "Le Regency TR-1 est le premier poste à transistors vendu au public."),
 (1958, C, D, "Kilby grave un circuit entier", "Plusieurs composants sur un seul morceau : la puce est née."),
 (1971, C, D, "Intel vend un microprocesseur", "Le 4004 réunit 2 300 transistors. C'est un ordinateur sur une puce."),
 (2007, Q, D, "L'iPhone change nos poches", "Ton téléphone contient aujourd'hui des milliards de transistors.")]),
}
SOURCES = {("12-19", 0): "https://www.history.com/this-day-in-history/a-christmas-carol-is-published",
 ("12-22", 0): "https://www.pbs.org/newshour/health/i-have-seen-my-death-how-the-world-discovered-the-x-ray"}
MOIS = "janvier février mars avril mai juin juillet août septembre octobre novembre décembre".split()
nb = " "
def typo(t):
    t = t.replace("'", "’").replace("« ", "«" + nb).replace(" »", nb + "»")
    for s in "?!:;": t = t.replace(" " + s, nb + s)
    return re.sub(r"(\d) (?=\w)", "\\1" + nb, t)
out, err = {}, []
for j, (hs, rs) in J.items():
    m, d = j.split("-")
    if len(hs) != 5 or len(rs) != 4: err.append(f"{j} : il faut 5 histoires et 4 rebonds")
    ans = [hs[0][0]] + [r[0] for r in rs]
    if ans != sorted(ans): err.append(f"{j} : rebonds dans le désordre")
    for x in hs: 
        if len(x[2]) > 42 or len(x[3]) > 130: err.append(f"{j} {x[0]} : texte trop long")
    for x in rs:
        if len(x[3]) > 44 or len(x[4]) > 130: err.append(f"{j} {x[0]} : rebond trop long")
    out[j] = {"source": f"https://fr.wikipedia.org/wiki/{int(d)}_{MOIS[int(m)-1]}",
      "histoires": [{"an": a, "dom": o, "titre": typo(t), "texte": typo(p), **({"source": SOURCES[j, i]} if (j, i) in SOURCES else {})} for i, (a, o, t, p) in enumerate(hs)],
      "ricochet": [{"an": a, "dom": o, "lien": l, "titre": typo(t), "texte": typo(p)} for a, o, l, t, p in rs]}
if err: sys.exit("\n".join(err))
p = pathlib.Path(__file__).parent.parent / "app/src/main/assets/histoires.json"
p.write_text(json.dumps(out, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
print(len(out), "jours,", sum(len(v["histoires"]) for v in out.values()), "histoires")
