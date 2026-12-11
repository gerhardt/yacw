# -*- coding: utf-8 -*-
# Generates app/src/main/res/values*/strings_backup.xml (General → Back up and restore, 11 languages).
# Usage: python3 tools/gen_backup_strings.py app/src/main/res
import os, sys
RES = sys.argv[1]
KEYS = ["backup_title", "backup_save", "backup_save_summary", "backup_restore", "backup_restore_summary", "backup_saved",
        "backup_save_failed", "backup_bad_file", "backup_restore_confirm", "backup_restore_button", "backup_restored"]
L = {
"en": ["Back up and restore", "Back up settings", "Saves all settings, your installed fonts and the effect image in a file of your choice",
       "Restore settings", "Loads the settings from a backup file", "Settings saved", "The backup could not be saved",
       "This file is not a backup of this app", "All current settings are replaced by those in the backup. Fonts from the backup are added.",
       "Restore", "Settings restored"],
"de": ["Sichern und wiederherstellen", "Einstellungen sichern", "Speichert alle Einstellungen, deine installierten Schriften und das Effektbild in einer Datei deiner Wahl",
       "Einstellungen wiederherstellen", "Lädt die Einstellungen aus einer Sicherungsdatei", "Einstellungen gesichert", "Die Sicherung konnte nicht gespeichert werden",
       "Diese Datei ist keine Sicherung dieser App", "Alle aktuellen Einstellungen werden durch die der Sicherung ersetzt. Schriften aus der Sicherung werden hinzugefügt.",
       "Wiederherstellen", "Einstellungen wiederhergestellt"],
"fr": ["Sauvegarder et restaurer", "Sauvegarder les réglages", "Enregistre tous les réglages, vos polices installées et l’image d’effet dans un fichier de votre choix",
       "Restaurer les réglages", "Charge les réglages depuis un fichier de sauvegarde", "Réglages sauvegardés", "La sauvegarde n’a pas pu être enregistrée",
       "Ce fichier n’est pas une sauvegarde de cette appli", "Tous les réglages actuels seront remplacés par ceux de la sauvegarde. Les polices de la sauvegarde seront ajoutées.",
       "Restaurer", "Réglages restaurés"],
"it": ["Backup e ripristino", "Esegui backup delle impostazioni", "Salva tutte le impostazioni, i caratteri installati e l’immagine dell’effetto in un file a tua scelta",
       "Ripristina impostazioni", "Carica le impostazioni da un file di backup", "Impostazioni salvate", "Impossibile salvare il backup",
       "Questo file non è un backup di questa app", "Tutte le impostazioni attuali saranno sostituite da quelle del backup. I caratteri del backup verranno aggiunti.",
       "Ripristina", "Impostazioni ripristinate"],
"es": ["Copia de seguridad y restauración", "Guardar ajustes", "Guarda todos los ajustes, tus fuentes instaladas y la imagen del efecto en un archivo de tu elección",
       "Restaurar ajustes", "Carga los ajustes desde un archivo de copia de seguridad", "Ajustes guardados", "No se pudo guardar la copia de seguridad",
       "Este archivo no es una copia de seguridad de esta app", "Todos los ajustes actuales se sustituirán por los de la copia. Se añadirán las fuentes de la copia.",
       "Restaurar", "Ajustes restaurados"],
"pt": ["Cópia de segurança e restauro", "Guardar definições", "Guarda todas as definições, as fontes instaladas e a imagem do efeito num ficheiro à sua escolha",
       "Restaurar definições", "Carrega as definições de um ficheiro de cópia de segurança", "Definições guardadas", "Não foi possível guardar a cópia de segurança",
       "Este ficheiro não é uma cópia de segurança desta app", "Todas as definições atuais serão substituídas pelas da cópia. As fontes da cópia serão adicionadas.",
       "Restaurar", "Definições restauradas"],
"nl": ["Back-up en herstel", "Instellingen back-uppen", "Slaat alle instellingen, je geïnstalleerde lettertypen en de effectafbeelding op in een bestand naar keuze",
       "Instellingen herstellen", "Laadt de instellingen uit een back-upbestand", "Instellingen opgeslagen", "De back-up kon niet worden opgeslagen",
       "Dit bestand is geen back-up van deze app", "Alle huidige instellingen worden vervangen door die uit de back-up. Lettertypen uit de back-up worden toegevoegd.",
       "Herstellen", "Instellingen hersteld"],
"pl": ["Kopia zapasowa i przywracanie", "Zapisz ustawienia", "Zapisuje wszystkie ustawienia, zainstalowane czcionki i obraz efektu w wybranym pliku",
       "Przywróć ustawienia", "Wczytuje ustawienia z pliku kopii zapasowej", "Ustawienia zapisane", "Nie udało się zapisać kopii zapasowej",
       "Ten plik nie jest kopią zapasową tej aplikacji", "Wszystkie bieżące ustawienia zostaną zastąpione ustawieniami z kopii. Czcionki z kopii zostaną dodane.",
       "Przywróć", "Ustawienia przywrócone"],
"sv": ["Säkerhetskopiera och återställ", "Säkerhetskopiera inställningar", "Sparar alla inställningar, dina installerade typsnitt och effektbilden i en fil du väljer",
       "Återställ inställningar", "Läser in inställningarna från en säkerhetskopia", "Inställningarna sparades", "Säkerhetskopian kunde inte sparas",
       "Filen är ingen säkerhetskopia av den här appen", "Alla nuvarande inställningar ersätts med dem i säkerhetskopian. Typsnitt från säkerhetskopian läggs till.",
       "Återställ", "Inställningarna återställdes"],
"da": ["Sikkerhedskopiér og gendan", "Sikkerhedskopiér indstillinger", "Gemmer alle indstillinger, dine installerede skrifttyper og effektbilledet i en fil efter eget valg",
       "Gendan indstillinger", "Indlæser indstillingerne fra en sikkerhedskopi", "Indstillingerne blev gemt", "Sikkerhedskopien kunne ikke gemmes",
       "Filen er ikke en sikkerhedskopi af denne app", "Alle nuværende indstillinger erstattes af dem i sikkerhedskopien. Skrifttyper fra sikkerhedskopien tilføjes.",
       "Gendan", "Indstillingerne blev gendannet"],
"cs": ["Zálohování a obnovení", "Zálohovat nastavení", "Uloží všechna nastavení, nainstalovaná písma a obrázek efektu do souboru podle vašeho výběru",
       "Obnovit nastavení", "Načte nastavení ze záložního souboru", "Nastavení uloženo", "Zálohu se nepodařilo uložit",
       "Tento soubor není zálohou této aplikace", "Všechna současná nastavení budou nahrazena nastaveními ze zálohy. Písma ze zálohy budou přidána.",
       "Obnovit", "Nastavení obnoveno"],
}

def esc(t):
    return t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "\\'").replace('"', '\\"')

for lang, strs in L.items():
    assert len(strs) == len(KEYS), lang
    d = os.path.join(RES, "values" if lang == "en" else "values-" + lang)
    out = ['<?xml version="1.0" encoding="utf-8"?>', '<!-- Generated by tools/gen_backup_strings.py -->', '<resources>']
    out += [f'    <string name="{k}">{esc(v)}</string>' for k, v in zip(KEYS, strs)]
    out.append('</resources>')
    open(os.path.join(d, "strings_backup.xml"), "w", encoding="utf-8").write("\n".join(out) + "\n")
print("ok", len(L))
