# Ptask (Android)

Application Android native (**Kotlin + Jetpack Compose + Material 3**) réécrite à partir de la PWA **Ptask v1.12**, conservant l'ensemble des fonctionnalités, de la logique métier, des textes en français et du système de thème dynamique HSL.

## Fonctionnalités principales

- **5 onglets adaptatifs** (`NavigationBar` sur téléphone, `NavigationRail` sur grand écran) :
  - **Tâches** : `Aujourd'hui` (anneau de progression, `Ma journée`, jauge de charge, bannières rituel/série/retards/bilan, ajout rapide en langage naturel, Essentiel du jour max 3, boîte de réception, tâches partagées, habitudes du jour), `Journée` (planning horaire avec couloirs de chevauchement, zone « À placer » et planification automatique), `7 jours`, `Toutes` et recherche.
  - **Agenda** : calendrier mensuel teinté selon la charge avec pastilles de groupes et liste du jour sélectionné.
  - **Habitudes** : séries quotidiennes, fréquence, rappel, objectif lié et matrice interactive 7 jours.
  - **Objectifs** : objectifs personnels avec progression détaillée et section optionnelle d'objectifs partagés (avec QR code d'invitation).
  - **Bilan** : bilan du soir (déverrouillé à 18h00), charge des 7 prochains jours, statistiques et comparatif hebdomadaire, rituel du dimanche (déverrouillé le dimanche), résumé de concentration, barres 7 jours, régularité des habitudes et notes récentes.
- **Écrans plein écran animés** : *Ma journée*, *Bilan du soir* multi-étapes (emoji + note) et *Rituel du dimanche* en 5 étapes (tri des retards, équilibrage avec annulation, intention et top 3 de lundi).
- **Minuteur de concentration** : cadran circulaire 60 repères (15/25/45/60 min), pause, +5 min, pause de 5 min, barre flottante réduite et cumul du temps.
- **Persistance locale** : base **Room** (groupes, objectifs, tâches, habitudes, bilans) + **DataStore** (préférences, thème, horaires, minuteur, conversations), export/import JSON et réinitialisation sécurisée (`SUPPRIMER`).

## Intégrations optionnelles

- **Objectifs partagés (Supabase)** : définissez `SUPABASE_URL` et `SUPABASE_PUBLISHABLE_KEY` dans le panneau **Secrets** (ou `.env` selon `.env.example`) pour activer la création/connexion de compte et le partage collaboratif.
- **Assistant IA (Gemini)** : optionnel ; chaque utilisateur peut renseigner sa propre clé API Gemini dans **Paramètres → Configurer l'assistant Gemini** (stockée localement sur l'appareil).
