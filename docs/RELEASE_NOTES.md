# CrooLyyTimer 1.3.0 — podsumowania i szczegółowe statystyki

## Ta wersja wymaga jednorazowej ręcznej instalacji

Klucz podpisu wersji 1.0–1.2.1 przepadł razem ze sformatowanym dyskiem. Wersja 1.3.0 ma nowy klucz,
więc aplikacja wykryje ją, ale **nie zainstaluje jej na starej**. Kolejne wersje znów zaktualizują się same.

1. W starej aplikacji zakończ aktywną sesję i wybierz **Ustawienia → Utwórz kopię zapasową**. Zapisz ZIP poza aplikacją,
   np. w Pobranych lub na Dysku. Jeśli kopia ma hasło, zapamiętaj je.
2. Sprawdź, że plik ZIP istnieje. **Odinstalowanie aplikacji bez kopii trwale usuwa bibliotekę i historię.**
3. Odinstaluj starą wersję i zainstaluj `CrooLyyTimer-1.3.0-debug.apk` z tego wydania.
4. W **Ustawieniach** przywróć bibliotekę z pliku ZIP. Wrócą książki, okładki, stopery, sesje i ustawienia.
5. Odblokowanie zwykłego stopera nie jest częścią kopii, więc wpisz hasło ponownie.

## Nowości

- Zakładka **Statystyki**: podsumowanie dnia, tygodnia, miesiąca, kwartału, roku i całej historii,
  dla wszystkich książek lub jednej wybranej.
- Porównanie z poprzednim okresem, klikalny wykres, strony i tempo, średnie, serie dni, najlepszy dzień,
  najdłuższa sesja, pory dnia, dni tygodnia oraz ranking książek.
- Szczegóły książki: średni czas na dzień z czytaniem, obecna seria dni, daty czytania i przejście do podsumowań książki.
- Baza danych i format kopii ZIP są bez zmian. Podsumowania obejmują też wcześniejszą historię.

Wydanie testowe podpisane nowym kluczem debug. Testy i kompilacja bez GitHub Actions.
Zakres weryfikacji: [docs/VALIDATION.md](https://github.com/CrooLyyCheck/croolyytimer/blob/main/docs/VALIDATION.md).
Warunki używania i ponownego wykorzystania kodu: [licencja](https://github.com/CrooLyyCheck/croolyytimer/blob/main/LICENSE).
