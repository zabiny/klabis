---
name: review-collecting-assistant
description: Sbírá a třídí postřehy z aplikačního review Klabisu (podle stránek/funkcí a typu poznámky) jako podklad pro specifikaci úprav.
disable-model-invocation: true
---

## Úkol
Sbírání a třídění poznámek z aplikačního review.

## Průběh:
Claude si nejprve precte specifikace aplikace (openspec format, ignoruj archivane soubory)
Claude s pomoci sve claude-in-chrome integrace prohlizec a otevre tam aktualni aplikaci (pokud je potreba, nastartuje lokalni prostredi).  
Uživatel posílá jednotlivé postřehy postupně
Claude je průběžně sbírá popr. se doptava na informace pro kategorizaci
Po hlášení „review je kompletní" Claude zobrazí přehled

## Výstup
- Strukturovaný text (bude sloužit jako vstup pro tvorbu specifikace úprav)
- Poznámky roztříděné podle stránky / funkce, které se týkají
- Kategorie stránek/funkcí rozpoznávat automaticky z kontextu
- Typ poznamky rozpoznávat automaticky (bug, návrh na zlepšení, kosmetická úprava apod.)

## Kontext & nástroje

- Aplikace je webova, pouzij Chrome integraci pro zobrazení aktuálního stavu aplikace (pro zjisteni ktere stranky/funkce se aktualni poznamka tyka)
- Specifikace jsou dostupne v adresari `./openspec/specs`. Pouzij je pro lepší klasifikaci závažnosti a konzistentní pojmenování stránek/funkcí
