# CyberGuard AI : assistant intelligent de détection des cybermenaces

CyberGuard AI est une plateforme web pour détecter, analyser et comprendre les menaces informatiques. Elle s'appuie sur trois sources : NVD, PhishTank et MITRE ATT&CK.

| Couche | Technologie |
|---|---|
| Frontend | Angular 22 (standalone components, signals), dans `frontend/` |
| Backend | Java 21+ / Spring Boot 3.5 (REST, Spring Security + JWT, JPA), dans `backend/` |
| Base de données | PostgreSQL 16 (via `docker-compose.yml`) |
| Reporting | Power BI, connecté aux vues SQL de `database/powerbi_views.sql` |

## Démarrage rapide

### 1. Base de données

```bash
docker compose up -d          # PostgreSQL sur localhost:5432 (utilisateur root / mot de passe root)
```

> Sans Docker, vous pouvez lancer le backend avec une base H2 en mémoire (profil `h2`, voir ci-dessous). Les données sont alors perdues à chaque arrêt.

### 2. Backend (port 8080)

```bash
cd backend
mvn spring-boot:run                                        # avec PostgreSQL
mvn spring-boot:run -Dspring-boot.run.profiles=h2          # sans PostgreSQL
```

Au premier démarrage, le backend crée automatiquement :

- les tables ;
- 2 comptes de démonstration ;
- 15 CVE de référence ;
- la matrice MITRE ATT&CK (14 tactiques, 30 techniques, en français) ;
- 4 sources de données ;
- des alertes d'exemple.

| Compte | Mot de passe | Espace |
|---|---|---|
| `client@cyberguard.ai` | `Client@1234` | Client |
| `admin@cyberguard.ai` | `Admin@1234` | Administrateur |

### 3. Frontend (port 4200)

```bash
cd frontend
npm install
npm start          # ng serve : http://localhost:4200 (les appels /api sont redirigés vers :8080)
```

> **Windows : erreur « l'exécution de scripts est désactivée sur ce système » ?**
> PowerShell bloque `npm.ps1` et `ng.ps1`. Deux solutions :
> - exécutez une fois `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` ;
> - ou utilisez `npm.cmd start` / `npx.cmd ng serve`.

## Répartition des interfaces

| Membre | Interfaces | Frontend (`frontend/src/app/pages/`) | Backend principal |
|---|---|---|---|
| 1 | Profil client, Dashboard client | `client/profile/`, `client/dashboard/` | `ProfileController`, `DashboardController`, `ProfileService`, `DashboardService` |
| 2 | Email Analyzer, URL Checker | `client/email-analyzer/`, `client/url-checker/` | `EmailAnalyzerService`, `UrlCheckerService` |
| 3 | Vulnerability Explorer, Details | `client/vulnerabilities/` | `VulnerabilityController`, `VulnerabilityService` |
| 4 | Threat Alerts, MITRE Explorer | `client/alerts/`, `client/mitre/` | `ThreatAlertService`, `MitreService` |
| 5 | Admin Profile, Admin Dashboard | `admin/admin-profile/`, `admin/admin-dashboard/` | `DashboardService.admin()` |
| 6 | Users Management, Data Sources | `admin/users/`, `admin/data-sources/` | `AdminService`, `DataSyncService` |

Les éléments transverses sont partagés par toute l'équipe :

- authentification JWT : `security/`, `core/auth.*` ;
- chatbot : `ChatbotService`, `GeminiClient`, `layout/chatbot.ts` ;
- système de recommandation : `RecommendationService` ;
- composants graphiques : `shared/ui.ts`.

## Fonctionnalités principales

- **Email Analyzer** : analyse heuristique du phishing. Elle détecte l'urgence, les demandes d'identifiants, l'usurpation de marque, les liens vers une adresse IP ou raccourcis et les pièces jointes dangereuses. Elle produit un score de 0 à 100, un verdict et des recommandations.
- **URL Checker** : vérifie la réputation du domaine (liste noire alimentée par PhishTank et OpenPhish) et la structure de l'URL. Elle détecte notamment le punycode, les adresses IP, les extensions suspectes et les noms de marque dans un domaine non officiel.
- **Alertes automatiques** : une alerte est créée quand une analyse donne un risque élevé ou critique, et quand la synchronisation NVD importe une CVE critique.
- **Système de recommandation personnalisé** (page *Recommandations*, `RecommendationEngine`) : un plan d'action priorisé (priorité de 0 à 100), où chaque recommandation explique « Pourquoi ? ». Le moteur est hybride et combine six sources :
  1. **Profil** : 2FA, ancienneté du mot de passe, notifications, technologies déclarées. Ces recommandations disparaissent d'elles-mêmes une fois le problème corrigé.
  2. **Comportement** : emails de phishing, demandes d'identifiants ou de paiement, liens dangereux et sites sans HTTPS repérés dans vos analyses des 30 derniers jours.
  3. **Menaces** : alertes ouvertes regroupées par catégorie, les alertes personnelles pesant plus que la veille globale.
  4. **Filtrage par contenu** : les CVE de la base NVD (CVSS ≥ 7) qui correspondent au *parc technologique* déclaré par l'utilisateur.
  5. **MITRE ATT&CK** : les mesures de protection des techniques liées aux menaces rencontrées.
  6. **Tendances (filtrage collaboratif)** : les menaces qui touchent d'autres utilisateurs et que vous n'avez pas encore rencontrées.

  L'utilisateur marque chaque recommandation comme *appliquée* ou *ignorée*. Ce choix est mémorisé, peut être annulé et alimente un **indice de protection** et un **taux d'application**. Le tableau de bord affiche le top 3, le chatbot répond à « Que dois-je faire en priorité ? », et l'administrateur voit les recommandations les plus fréquentes et le taux d'adoption.
- **Chatbot propulsé par Google Gemini** (si `GEMINI_API_KEY` est définie).
  - **Réponses ancrées dans les données** : avant chaque appel, le backend ajoute les fiches des CVE et techniques MITRE citées (tirées de la base), le parc technologique, l'état de la 2FA et les 5 recommandations prioritaires de l'utilisateur. Ainsi, « Que dois-je faire ? » obtient une réponse personnalisée, et le modèle n'invente pas de score CVSS.
  - **Mémoire de conversation** : les 10 derniers échanges sont conservés. Le bouton ↺ démarre une nouvelle conversation.
  - **Garde-fous** : le chatbot reste sur un usage défensif (pas de malware ni de kit de phishing), et aucune donnée d'identité (nom, email) n'est envoyée à Google. Il est limité à 15 appels par minute et par utilisateur.
  - **Repli automatique sur le moteur local** sans clé, en cas de quota dépassé ou d'API indisponible. Le moteur local répond à partir de règles, de la base CVE et de MITRE. Un badge `GEMINI` ou `LOCAL` dans la fenêtre indique le moteur actif.
  - Exemples : « Explique CVE-2021-44228 », « T1566 », « Que dois-je faire en priorité ? ».
- **Synchronisation des sources** (page *Sources de données*, ou automatique toutes les heures selon l'intervalle configuré) :
  - **NVD** : API CVE 2.0, CVE publiées ces 7 derniers jours. Une clé API est facultative.
  - **PhishTank** : nécessite une clé d'application, à placer dans l'URL via `{apiKey}`.
  - **MITRE** : bundle STIX officiel, d'environ 40 Mo.
  - **Flux personnalisé** : fichier texte avec une URL ou un domaine par ligne.

## Power BI

1. Démarrez le backend au moins une fois avec PostgreSQL : les tables sont créées automatiquement.
2. Créez les vues :
   ```bash
   docker exec -i cyberguard-db psql -U root -d cyberguard < database/powerbi_views.sql
   ```
3. Dans Power BI Desktop : *Obtenir les données → PostgreSQL*, serveur `localhost`, base `cyberguard`, utilisateur `root`, mot de passe `root`. Importez les vues `v_pbi_*` :
   - analyses ;
   - tendance quotidienne ;
   - alertes ;
   - vulnérabilités ;
   - MITRE ;
   - utilisateurs.

## API REST (résumé)

| Endpoint | Description |
|---|---|
| `POST /api/auth/register`, `POST /api/auth/login` | Inscription / connexion, qui renvoie un JWT |
| `GET/PUT /api/profile`, `PUT /api/profile/password`, `PUT /api/profile/preferences`, `GET/PUT /api/profile/security` | Profil |
| `GET /api/dashboard` | Tableau de bord client |
| `POST /api/emails/analyze`, `GET /api/emails`, `DELETE /api/emails/{id}` | Email Analyzer |
| `POST /api/urls/check`, `GET /api/urls`, `DELETE /api/urls/{id}` | URL Checker |
| `GET /api/vulnerabilities?q=&severity=&minScore=&vendor=&year=&sort=&page=`, `GET /api/vulnerabilities/{cveId}`, `GET /api/vulnerabilities/stats` | Vulnérabilités |
| `GET /api/alerts`, `GET /api/alerts/stats`, `PATCH /api/alerts/{id}/status`, `DELETE /api/alerts/{id}` | Alertes |
| `GET /api/mitre/tactics`, `GET /api/mitre/tactics/{id}/techniques`, `GET /api/mitre/techniques?q=`, `GET /api/mitre/techniques/{id}` | MITRE ATT&CK |
| `GET /api/recommendations`, `PUT/DELETE /api/recommendations/{key}/feedback`, `PUT /api/recommendations/technologies`, `GET /api/admin/recommendations/stats` | Système de recommandation |
| `POST /api/chat` (`{ message, history }`), `GET /api/chat/status` | Chatbot (Gemini ou moteur local) |
| `/api/admin/**` (rôle ADMIN) | Dashboard, utilisateurs, sources de données, synchronisation |

## Configuration (variables d'environnement)

| Variable | Valeur par défaut |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/cyberguard` |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `root` |
| `JWT_SECRET` | clé de développement, **à changer en production** |
| `CORS_ORIGINS` | `http://localhost:4200` |
| `GEMINI_API_KEY` | *(vide)* : clé Google AI Studio. Sans clé, le chatbot utilise le moteur local |
| `GEMINI_MODEL` | `gemini-flash-latest` : alias du dernier modèle Flash stable. Exemple pour figer la version : `gemini-3.8-flash` |

### Activer le chatbot Gemini

1. Créez une clé gratuite sur https://aistudio.google.com/apikey.
2. Définissez la variable avant de lancer le backend. Ne la mettez jamais dans le code ni dans Git.
   ```powershell
   $env:GEMINI_API_KEY = "votre-cle"
   java -jar target\cyberguard-backend-1.0.0.jar
   ```
3. Au démarrage, le journal affiche `Chatbot : Google Gemini activé`, et le badge **GEMINI** apparaît dans la fenêtre du chatbot.

> Les questions posées au chatbot sont envoyées à Google pour traitement. Consultez les conditions de l'API Gemini avant un usage en production : avec l'offre gratuite, les échanges peuvent servir à améliorer les produits Google.
