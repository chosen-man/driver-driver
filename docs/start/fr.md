# Driver Driver pour Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · **Français** · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Trouve des pilotes graphiques pour ton émulateur, suis les créateurs sur GitHub et note la version qui fonctionne pour chaque jeu.

**[Télécharger le dernier APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> Les menus de la version 0.9.3 sont en anglais. L’APK installe Driver Driver. Le ZIP ou l’ADPKG est le fichier à sélectionner dans ton émulateur.

## Faut-il changer de pilote ?

Si le jeu tourne bien et que l’image est correcte, garde le pilote système. Si des textures disparaissent ou que le jeu plante, un autre pilote peut aider. Vérifie d’abord que ton émulateur accepte les pilotes externes. Turnip vise certaines puces Qualcomm Adreno. N’utilise pas de pilotes Adreno sur une puce Mali.

## Faire un essai sur un jeu

1. Sur GitHub, installe le fichier **.apk** de la rubrique **Assets**. Driver Driver demande Android 8 ou plus récent. Certains pilotes exigent une version plus récente. Pas besoin de root ni de compte GitHub.
2. Choisis **Simple** pour ton premier pilote ou **Advanced** pour comparer les versions. Le guide te fait essayer les commandes de l’appli. Tu peux le quitter avec **Skip**.

<img src="../screenshots/guide/modes.png" alt="Choisis Simple ou Advanced" width="640">

3. Appuie sur **Choose a folder**. Dans le sélecteur de fichiers d’Android, crée un dossier **Drivers** dans Documents. Ouvre-le, puis confirme avec **Utiliser ce dossier** et **Autoriser**.
4. Vérifie le modèle de ta puce graphique et lis les notes du créateur. En cas de doute, garde le pilote système. Sinon, télécharge un seul fichier ZIP ou ADPKG et laisse-le tel quel.

<img src="../screenshots/guide/simple-start.png" alt="Choisis le dossier où enregistrer les pilotes" width="640">

## Essaie un pilote et reviens à l’ancien si nécessaire

Après le téléchargement, appuie sur **Show install steps**. En mode avancé, ouvre **My drivers → Install guide**. Note le pilote actuel. Dans les réglages graphiques du jeu sur l’émulateur, cherche **Pilote GPU** ou **Driver manager**. Importe et sélectionne le fichier. Relance le jeu et teste la même scène.

<img src="../screenshots/guide/install.png" alt="Repère le dossier et le nom du fichier avant d’ouvrir l’émulateur" width="640">

Si le résultat est moins bon, ferme le jeu, sélectionne **Système**, **Par défaut** ou le dernier pilote qui fonctionnait, puis relance le jeu. Le pilote d’Android reste intact.

<img src="../screenshots/guide/switch-back.png" alt="Reviens au dernier pilote qui fonctionnait" width="640">

## Suivre un créateur

En mode **Advanced**, termine le guide ou appuie sur **Skip**. Ouvre **Drivers → Creators → Add own** et appuie sur **Continue** si le bouton apparaît. Colle l’adresse du dépôt GitHub public ou saisis `auteur/dépôt`, puis appuie sur **Add source**. Cherche les pilotes dans **Releases**. Évite les archives du code source générées par GitHub.

**[Signaler un problème](https://github.com/chosen-man/driver-driver/issues/new)** · Précise le GPU, la version d’Android, l’émulateur, le jeu et le nom du fichier. Garde tes codes, données personnelles et fichiers privés pour toi.
