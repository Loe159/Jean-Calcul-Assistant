# Tester et voir Jean-Calcul avec un agent

Lire `AGENTS.md`, `docs/agents/DEVICE.md` et la skill `device-check`. Pour un simple
contrôle visuel, les previews headless (`scripts/preview`, `docs/agents/PREVIEWS.md`)
sont plus rapides. Aucune clé API vision n'est nécessaire : l'agent qui
implémente ouvre lui-même les PNG avec son outil vision natif.

## Préparer une fois

Linux x86_64 avec KVM accessible, JDK 25, Python 3.10+, Android SDK.
Placer `java`, `adb`, `emulator` et `avdmanager` dans PATH, ou définir
`ANDROID_HOME`. Le wrapper Gradle est inclus. Installer les paquets SDK :

```sh
sdkmanager --channel=3 'platforms;android-37.0' 'build-tools;37.0.0' \
  'platform-tools' 'emulator' 'system-images;android-35;google_apis;x86_64'
```

Lire et accepter les licences Android avec `sdkmanager --licenses`.
Sous NixOS, utiliser `nix develop` (voir `flake.nix`) : le SDK, le JDK,
Python et les binaires Android adaptés à NixOS sont fournis ensemble.
Le SDK Nix inclut les licences acceptées par sa configuration explicite.
Dans `nix develop`, Gradle compile avec ce SDK même en lecture seule (aapt2 Nix).
Si `~/Android/Sdk` existe et est inscriptible, le lanceur le préfère pour Gradle
et conserve les outils Nix pour créer et démarrer son AVD. Ce SDK local doit
contenir les Build Tools 36 et la plateforme Android 37.

## Une commande par tentative

```sh
python3 e2e/run.py --run-id issue54 --attempt 1
python3 e2e/report.py e2e-artifacts/issue54/attempt-1
```

Le lanceur crée **son propre AVD vierge**, sans compte, sans snapshot, API 35,
et ne réutilise jamais un appareil connecté. Port ADB par défaut 5580 (réglable
avec `--port`). Toutes les commandes ADB et Gradle ciblent ce numéro de série.
Le lanceur demande la coupure du réseau Android avant les tests. La variante
`-Pjeancalcul.emulator=true` désactive aussi les contrôles de mise à jour publique :
un service système peut réactiver le Wi-Fi, mais aucun aperçu externe ne doit
interrompre les scénarios par une fenêtre d'installation. L'APK ARM64 distribué
garde ses mises à jour automatiques. L'app ne reçoit que du texte synthétique.
Ne jamais installer des données, comptes, secrets ou conversations personnels
dans cet AVD.

Le lanceur compile les APK de l’app et des tests, les installe, puis exécute
l’instrumentation Compose et les actions UI Automator/ADB. Il enregistre les
captures plein écran et leurs empreintes SHA-256. Par défaut, le rapport indique
`NOT_RUN` pour les tests JVM et lint. L’option `--with-gates` les exécute aussi.
Les erreurs instrumentées sont détectées même si `am instrument` renvoie zéro.
Les PNG restent dans le stockage privé de cette app debug et sont lus via
`adb exec-out run-as` ; pas de dépendance au nettoyage asynchrone du stockage partagé.
Chaque scénario efface les données de la seule application synthétique de cet AVD
puis amorce ses fournisseurs et conversations de test. Le test de persistance vérifie
séparément la recréation de l’activité sans effacer Room. Le serveur vLLM de test
répond sur la boucle locale ; aucun compte ni service d’inférence externe n’est utilisé.
Un échec arrête la tentative et conserve les preuves partielles avec NOT_RUN.
Boot limité à 240 s, build/tests à 1500 s, scénario à 120 s. Les logs enregistrés
sont expurgés (chemin personnel, jetons usuels, emails) ; les inspecter avant partage.
Pas de dump global des logs Android ni de données d'autres applications.

La compression et les dimensions du PNG sont vérifiées dans le test, puis le
fichier est écrit atomiquement et synchronisé. Les captures et lectures ADB
ont chacune au plus trois essais techniques bornés ; un scénario en échec
n’est jamais relancé silencieusement. Un PNG vide ou tronqué est refusé.

Captures : chat vide, message, reset, réglages, sombre, 360×640 dp, police 200 %,
clavier réellement visible, animations réduites et défaut visuel volontaire.
Ce dernier est une surcouche rouge **dans le test uniquement**, absente de l'APK
applicatif. Sa revue doit être FAIL et le critère de détection PASS.

## Ouvrir et interagir

`index.html` est une galerie locale consultable dans un navigateur ; chaque PNG
est également ouvrable directement par l'agent (ex. `view_image`).
Pour manipuler l'application avec la fenêtre d'émulateur :

```sh
python3 e2e/run.py --run-id interactive --show-window --keep-emulator
adb -s emulator-5580 shell am start -n fr.loevan.jeancalcul.v2/io.github.mangi.eta.ui.MainActivity
adb -s emulator-5580 exec-out screencap -p > /tmp/jean-calcul.png
# Après inspection :
adb -s emulator-5580 emu kill
```

L'émulateur conservé ne contient toujours que les données synthétiques. Les
captures, APK et logs restent sous `e2e-artifacts/<run>/attempt-N/`, ignoré par Git.
Le rapport lie commit, modifications locales, APK et empreintes des captures.

## Boucle de revue, au plus trois tentatives

1. Lancer la tentative 1, ouvrir **chaque** image avec la vision native.
2. Dans `visual-review.json`, remplir chaque état : `status` PASS/FAIL/NOT_RUN,
   `observation` concrète, `opened_with` outil utilisé. Conserver `sha256`.
   Une image non ouverte ou une référence manquante reste NOT_RUN.
3. Exécuter `report.py` pour produire `report.md` et `index.html`. Une preuve
   modifiée invalide la revue correspondante. Le script ne fait aucun jugement UX.
4. Corriger les défauts constatés puis relancer avec le même `--run-id` et
   `--attempt 2`, puis 3 si nécessaire. Chaque dossier est immuable pour le lanceur.
   Après trois tentatives, arrêter et signaler les défauts restants ; ne pas
   contourner le budget en renommant le run. Une quatrième validation exige
   un accord utilisateur explicite, consigné dans le rapport, puis
   `--attempt 4 --extra-validation-authorized`. Ce drapeau n'est pas une
   autorisation en soi ; ne jamais l'ajouter automatiquement.
5. Fournir rapport, APK et preuves dans une PR vers
   `main`. Aucune fusion ni approbation automatique.

## Références Eta sélectionnées par l’utilisateur

Le dossier [Eta/docs/Screenshots](https://github.com/Mangi-11/Eta/tree/main/docs/Screenshots)
a été fourni par l’utilisateur pour cette revue. `references.json` épingle le
commit, les fichiers chat_home.jpg / settings.jpg et leurs hashes. Le lanceur
les télécharge dans le dossier `references/` de la tentative et vérifie les
empreintes ; pas de copie du code Eta, ni de redistribution des JPG dans Git.
Un échec réseau n'empêche pas les tests techniques : comparaison NOT_RUN.

L'agent ouvre les références **et** les captures V2, puis remplit
`_reference_comparison` dans `visual-review.json` : statut, outil, observation
comparative et `reference_sha256` (nom → hash du manifeste). Le rapport vérifie
les fichiers et les empreintes. PASS signifie comparaison exécutée et motivée
pour les états communs du prototype, pas parité fonctionnelle avec Eta.
Les écarts et états sans référence exacte doivent être précisés. Les captures
V2 restent des preuves candidates, jamais des références auto-approuvées.

## CI technique

La validation Android complète dans GitHub Actions utilise `--with-gates` et
publie les preuves.
Aucun appel vision, aucun secret `OPENAI_API_KEY`, aucun jugement UX en CI.
Vérification des garde-fous du rapport :

```sh
python3 -m unittest discover -s e2e -p 'test_*.py'
```

## Galerie #55

Les scénarios incluent aussi le menu natif, la galerie (bulles entrante/sortante
explicitement illustratives) et le dialogue COUI. Le numéro du rapport suit les
chiffres du run-id (`issue55` → #55). Les rapports historiques conservent leur
liste propre de captures. Les tests vérifient l'annulation de l'effacement,
la conservation du brouillon en navigation et le retour système depuis la galerie.

Une instruction utilisateur explicite peut autoriser une poursuite après la
quatrième tentative. Conserver le même run-id et les preuves précédentes ;
utiliser `--extra-validation-authorized --authorization-note '<instruction>'`
pour enregistrer l'autorisation dans chaque rapport. Aucun dépassement implicite.
Les échecs Smoke sont conservés en FAIL mais n'empêchent plus la collecte des
scénarios visuels indépendants si les APK sont disponibles. Un build ou scénario
inexploitable arrête toujours la collecte avec les preuves partielles.

La partition de données du nouvel AVD synthétique est limitée à 4 Gio. Le profil
Pixel 6 reste identique pour l'écran, l'API et la mémoire ; aucun compte ou
contenu personnel n'y est installé. Les anciens AVD ne sont pas modifiés.

Sans KVM, `--software-emulator` utilise aussi l’image Android complète
`system-images;android-35;google_apis;x86_64` et laisse dix minutes au démarrage. Cette solution peut rester trop lente ;
un démarrage incomplet conserve les tests instrumentés et la revue visuelle en NOT_RUN.

Gradle termine avant le démarrage de l’émulateur, y compris avec `--with-gates`.
L’instrumentation seule tourne ensuite avec Android. Une image Android complète
conserve le rendu, SystemUI et le clavier ; ATD ne permet pas cette revue visuelle
([limites documentées par Android](https://developer.android.com/studio/test/managed-devices#enable-atd)).
Les tests accordent POST_NOTIFICATIONS uniquement sur leur appareil synthétique,
avant chaque lancement, pour ne pas confondre une fenêtre système avec le résultat du chat.
Un résultat Gradle incomplet ne permet pas de réutiliser un ancien APK.

Après compilation, Gradle est complètement arrêté. Smoke et captures tournent
directement par `am instrument` pour éviter une seconde JVM pendant le rendu Android.
Le protocole AndroidJUnitRunner alimente le XML JUnit : noms exacts attendus, codes
de réussite par test, nombre de tests et fin normale sont tous requis. Un code de
sortie ADB égal à zéro ne suffit pas ; échecs, tests ignorés et interruptions restent FAIL.

Le profil de revue utilise désormais 720×1280 à 280 dpi, soit les mêmes
411×731 dp que 1080×1920 à 420 dpi. Le scénario petit écran reste 360×640 dp.
Le rapport relève le pic mémoire du seul émulateur lancé par le runner, la mémoire
disponible de son hôte et son code d’arrêt avant nettoyage ; aucune donnée personnelle
ni journal système global n’est collecté.

Le profil complet dispose de 4 Gio de RAM invitée. En diagnostic, `logcat` est
filtré sur l’UID exact de la seule application synthétique ; aucun flux global
ni compte personnel n’est lu. Le rapport distingue la mémoire hôte, la mémoire
invitée disponible et la perte du transport ADB d’un arrêt du processus émulateur.

Le rendu logiciel utilise désormais `swangle` (ANGLE + SwiftShader), après un
SIGSEGV du processus émulateur dans le chemin GLES SwiftShader classique. Ce
changement concerne le moteur de l’émulateur, sans désactiver les effets de l’app.
[Modes documentés par Android](https://developer.android.com/studio/run/emulator-acceleration).
