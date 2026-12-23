# CrooLyyTimer 1.3.1 — aktualizacje z git.croolyy.com

## Co się zmienia

- Aplikacja sprawdza i pobiera nowe wersje z [git.croolyy.com](https://git.croolyy.com/CrooLyyCheck/croolyytimer) zamiast z GitHuba.
- Z tego samego adresu pobiera dane do sprawdzenia hasła administratora. Hasło nadal jest sprawdzane tylko w telefonie.
- Baza danych, format kopii ZIP i pozostałe funkcje są bez zmian.

## Instalacja

**Z 1.3.0:** wybierz **Ustawienia → Aktualizacje → Pobierz aktualizację**, a potem **Zainstaluj aktualizację**.
Biblioteka, historia i odblokowanie stopera zostają.

**Z 1.2.1 lub starszej** potrzebna jest jednorazowa ręczna instalacja, bo te wersje mają inny klucz podpisu:

1. W starej aplikacji zakończ aktywną sesję i wybierz **Ustawienia → Utwórz kopię zapasową**. Zapisz ZIP poza aplikacją,
   np. w Pobranych lub na Dysku. Jeśli kopia ma hasło, zapamiętaj je.
2. Sprawdź, że plik ZIP istnieje. **Odinstalowanie aplikacji bez kopii trwale usuwa bibliotekę i historię.**
3. Odinstaluj starą wersję i zainstaluj `CrooLyyTimer-1.3.1-debug.apk` z tego wydania.
4. W **Ustawieniach** przywróć bibliotekę z pliku ZIP. Odblokowanie zwykłego stopera nie jest częścią kopii, więc wpisz hasło ponownie.

Wydanie testowe podpisane kluczem debug używanym od 1.3.0. Testy i kompilację wykonuje Forgejo Actions.
Warunki używania i ponownego wykorzystania kodu: [licencja](https://git.croolyy.com/CrooLyyCheck/croolyytimer/src/branch/main/LICENSE).
