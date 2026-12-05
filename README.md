# AgriMitra
Educational prototype. Java 21, Maven, MySQL, vanilla web frontend.

## Local setup
In MySQL Workbench run `CREATE DATABASE IF NOT EXISTS agrimitra_v2;`.
Open this folder in VS Code. In PowerShell run:
```
$env:DB_PASSWORD="your_mysql_password"
mvn spring-boot:run
```
For Bash use `export DB_PASSWORD='your_mysql_password'`. If your user is not root set DB_USERNAME too. Open http://localhost:8080. Tables initialize automatically. Register then log in to save advice. Never commit credentials.

## Railway
Push the project to your GitHub repository. Create a Railway project, add MySQL and deploy the GitHub repo as a service using the Dockerfile. Set DB_URL to jdbc:mysql://${{MySQL.MYSQLHOST}}:${{MySQL.MYSQLPORT}}/${{MySQL.MYSQLDATABASE}}, DB_USERNAME to ${{MySQL.MYSQLUSER}}, DB_PASSWORD to ${{MySQL.MYSQLPASSWORD}} (adjust service name). Generate a public domain in Networking. Railway may charge for usage. No deployment has been performed.

## Android
After deploying, edit mobile/capacitor.config.json server.url to your actual HTTPS Railway URL. In VS Code terminal run `cd mobile`, `npm install`, `npx cap add android`, `npx cap sync android`, `npx cap open android`. Build a debug APK using Android Studio or `cd android` then `gradlew.bat assembleDebug` (Windows) or `./gradlew assembleDebug` (Unix). Output android/app/build/outputs/apk/debug/app-debug.apk relative to mobile. This is a hosted-web wrapper for demonstration, not a production native app. No APK built here. PWA installation is available in supported browsers on HTTPS or localhost.

## Scope and limitations
Rule-based crop, symptom and irrigation advice; weather from Open-Meteo; accounts, profile and saved history stored in MySQL; official links for schemes and market prices (no live market feed); leaf photo preview only (no trained classifier); Kannada navigation and hero only (not full translation); cached frontend and local guide offline, not server features. Authentication uses BCrypt and server sessions; this is a classroom prototype, not production-hardened. Maven/MySQL integration and Android builds were not executed in the creation environment. Weather requires internet. Verify all modules locally before demonstration.

Version 3: default local database agrimitra_v2. Set DB_PASSWORD in PowerShell and run mvn clean spring-boot:run. Open localhost:8080/login.html. Separate account pages and dashboard added. Existing database schema unchanged. Market portal and leaf preview remain placeholders for live prices and trained inference. Kannada remains partial. APK not built.

## Consolidated release (read this first)
Use agrimitra_v2, not agrimitra. Existing tables/accounts retained. Set DB_PASSWORD and optionally DB_URL, then run Maven as above. For market prices set MARKET_API_KEY to your own data.gov.in API key locally and in Railway; commodity/state filters are passed to the provider. No sample prices are fabricated. Provider access and resource ID have not been live-tested. Leaf photo now computes image color percentages locally; this is NOT AI disease classification. Kannada covers navigation, account screens and common controls; dynamic advice and some explanatory text remain English. Offline guide is cached after a successful online visit. Existing app icons retained. Railway and Android instructions above remain applicable; no deployed URL or compiled APK included. Maven is unavailable in the creation environment, so Java build and integration remain unverified. Prior scope notes above describe earlier versions.
