# Aktualizacje bez sklepu

Od wersji 1.2 aplikacja sprawdza `updates.json` w publicznym repozytorium.
Przy uruchomieniu lub powrocie do aplikacji robi to najwyżej raz na 6 godzin.
W **Ustawienia → Aktualizacje** można sprawdzić dostępność ręcznie, wyłączyć sprawdzanie
automatyczne i wybrać uwzględnianie wydań testowych. Debug domyślnie uwzględnia wersje testowe.
Sprawdzanie przy uruchomieniu nie jest zadaniem okresowym działającym przy zamkniętej aplikacji.

Po wykryciu wersji pojawia się informacja z przejściem do ustawień. Wybierz **Pobierz aktualizację**,
a po pobraniu **Zainstaluj aktualizację**. Przy pierwszym użyciu Android poprosi o zezwolenie na
instalowanie z CrooLyyTimer. Następnie potwierdź aktualizację w instalatorze systemowym.
Pobieranie można anulować. Instalacja jest dostępna dopiero po zakończeniu aktywnej sesji,
również sesji wstrzymanej. Dane biblioteki i przyznane trwałe odblokowanie pozostają przy aktualizacji.

**Przejście z 1.1:** tę aktualizację trzeba zainstalować ręcznie z GitHub Releases. Dopiero 1.2+
zawiera aktualizator. Nie trzeba odinstalowywać aplikacji.

**Przejście z 1.0–1.2.1 na 1.3.0:** klucz tych wersji przepadł, a 1.3.0 ma nowy. Android wymaga
kopii ZIP, odinstalowania starej aplikacji, instalacji 1.3.0 i przywrócenia kopii. Bez ZIP-a dane przepadną.
Od 1.3.0 aktualizacje znów działają w aplikacji. Kroki są w [informacjach o wydaniu](RELEASE_NOTES.md).

## Wydanie kolejnej wersji przez właściciela

Wydania tworzy Forgejo Actions (`.forgejo/workflows/build.yml`) po wysłaniu zmian na `main` na git.croolyy.com.

1. Zwiększ `versionCode` i zmień `versionName` w `app/build.gradle.kts`.
2. Opisz zmiany w `docs/RELEASE_NOTES.md` (strona wydania) i krótko w `docs/UPDATE_NOTES.txt` (karta aktualizacji w aplikacji).
3. Wyślij commit na `main`.

Workflow testuje kod i buduje podpisane APK. Jeśli `versionName` nie ma jeszcze wydania, tworzy tag
`v<versionName>` i wydanie testowe z APK, sumą kontrolną i `updates.json`. Dopiero po publikacji plików
zmienia `updates.json` na `main`, a to udostępnia aktualizację aplikacjom. Zmiana bez nowego numeru tylko się buduje.
Przerwane wydanie dokończy ponowne uruchomienie workflow na `main`.

Klucz jest w sekrecie repozytorium `DEBUG_KEYSTORE_BASE64`. Workflow przerywa, jeśli SHA-256 certyfikatu jest inny niż
`b7e9309502bd640ac32ecfec6fc189473d983bae25671426b6f28a0cf93f1c75`. Trzymaj klucz także w co najmniej dwóch
miejscach poza repozytorium. Zmiana klucza wymaga osobnego planu migracji, bo aktualizator odrzuca inny certyfikat.

Proxy przed Forgejo musi przepuszczać żądania większe niż APK (około 25 MB), inaczej publikacja wydania się nie uda.

**Aplikacje 1.2–1.3.0** szukają aktualizacji na GitHubie. Znajdą tam 1.3.1, a kolejne wersje pobiorą już z git.croolyy.com.
Repozytorium na GitHubie, jego wydanie 1.3.1 i `updates.json` muszą więc zostać publiczne.

### Budowanie lokalne

Skopiuj `debug.keystore` do `~/.android/` (Windows: `%USERPROFILE%\.android\`). Bez niego Gradle po cichu utworzy inny klucz.
Uruchom `./gradlew assembleDebug`, a potem z JDK 21 w `JAVA_HOME`:

```powershell
python tools/prepare_update.py --apk app/build/outputs/apk/debug/app-debug.apk --channel preview --notes "Opis zmian dla użytkownika."
```

Skrypt sprawdza podpis i wersję APK, tworzy pliki w `artifacts/` i zmienia lokalny `updates.json`. Niczego nie publikuje.

## Kontrola i ograniczenia

Katalog ma limit 64 KiB, APK 128 MiB. Transfery korzystają wyłącznie z HTTPS i hosta
git.croolyy.com. Sprawdzane są: rozmiar, SHA-256, pakiet, wyższy numer wersji, minimum Androida
oraz certyfikat zgodny z instalacją i katalogiem. Kontrola jest powtarzana przed instalacją;
Android dodatkowo weryfikuje podpis przy instalowaniu. W aplikacji nie ma tokenu.

Pobrane APK jest w prywatnym cache. Po restarcie procesu może być użyte ponownie po kontroli.
Jeżeli Android usunie cache albo przerwie proces podczas transferu, pobieranie trzeba ponowić.
Sam instalator, zgody producenta i pełny przebieg aktualizacji wymagają próby na telefonie.
Ustawienia aktualizatora i jego cache są lokalne dla urządzenia i nie trafiają do kopii biblioteki ZIP.
