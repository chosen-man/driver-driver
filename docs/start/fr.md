# Driver Driver pour Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · **Français** · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Trouve des pilotes graphiques pour ton émulateur, suis les créateurs sur GitHub et note la version qui fonctionne pour chaque jeu. L’appli s’utilise sur téléphone, tablette, console portable ou Android TV avec un émulateur compatible.

**[Télécharger le dernier APK](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> L’APK installe Driver Driver. Le ZIP ou l’ADPKG est le fichier à sélectionner dans ton émulateur.

## Faut-il changer de pilote ?

Si le jeu tourne bien et que l’image est correcte, garde le pilote système. Si des textures disparaissent ou que le jeu plante, un autre pilote peut aider. Vérifie d’abord que ton émulateur accepte les pilotes externes. Turnip vise certaines puces Qualcomm Adreno. N’utilise pas de pilotes Adreno sur une puce Mali.

## Faire un essai sur un jeu

1. Sur GitHub, installe le fichier **.apk** de la rubrique **Assets**. Driver Driver demande Android 8 ou plus récent. Certains pilotes exigent une version plus récente. Pas besoin de root ni de compte GitHub.
2. Appuie sur le globe pour choisir la langue. Choisis <strong>Simple</strong> pour être guidé ou <strong>Avancé</strong> pour comparer les versions et suivre des créateurs. Tu pourras changer de langue dans <strong>Paramètres → Apparence → Langue</strong>.

<img src="images/fr-mode.png" alt="Choix du mode sur téléphone" width="210">

Dans le guide du mode <strong>Avancé</strong>, ouvre <strong>Créateurs</strong>, choisis qui suivre et appuie sur <strong>Terminé</strong>.

3. Choisis un dossier accessible depuis l’émulateur. À partir d’Android 10, <strong>Téléchargements → Driver Driver</strong> classe les fichiers par créateur. Si Android te le propose, tu peux aussi créer un dossier dans Documents.
4. Vérifie le modèle de ta puce graphique et lis les notes du créateur. En cas de doute, garde le pilote système. Sinon, télécharge un seul fichier ZIP ou ADPKG et laisse-le tel quel.

<img src="images/fr-home.png" alt="Versions filtrées par puce graphique sur une console portable" width="710">

## Essaie un pilote et reviens à l’ancien si nécessaire

Après le téléchargement, appuie sur <strong>Voir les étapes</strong>. En mode avancé, ouvre <strong>Mes pilotes → Guide d’installation</strong>. Note le pilote actuel. Dans les réglages graphiques du jeu sur l’émulateur, cherche **Pilote GPU** ou **Driver manager**. Importe et sélectionne le fichier. Relance le jeu et teste la même scène.

Si le jeu ne propose pas de menu de pilotes, regarde dans les réglages graphiques généraux de l’émulateur. Un changement à cet endroit peut affecter d’autres jeux.

<img src="images/fr-install.png" alt="Repère le dossier et le nom du fichier avant d’ouvrir l’émulateur" width="710">

Si le résultat est moins bon, ferme le jeu, sélectionne **Système**, **Par défaut** ou le dernier pilote qui fonctionnait, puis relance le jeu. Le pilote d’Android reste intact.

<img src="images/fr-recover.png" alt="Reviens au dernier pilote qui fonctionnait" width="710">

## Suivre un créateur

En mode <strong>Avancé</strong>, termine le guide ou appuie sur <strong>Passer</strong>. Ouvre <strong>Pilotes → Créateurs → Ajouter</strong> et appuie sur <strong>Continuer</strong> si le bouton apparaît. Colle l’adresse du dépôt GitHub public ou saisis `auteur/dépôt`, puis appuie sur <strong>Ajouter la source</strong>. Cherche les pilotes dans **Releases**. Évite les archives du code source générées par GitHub.

## [Eden Autopilot (bêta)](../eden-preview.md)

<strong>Avancé → Jeux → Eden Autopilot (bêta)</strong>

Cette fonction facultative nécessite Android 11 ou une version ultérieure et la version standard d’Eden 0.2.1 pour Android. Avec votre accord, Driver Driver vérifie et copie le fichier ZIP du pilote. Vous choisissez le pilote de chaque jeu dans Eden. En cas de problème, touchez l’icône en forme d’insecte.

<img src="images/fr-autopilot.png" alt="Eden Autopilot (bêta) · Essayer Autopilot · Plus tard · Signaler un problème" width="710">

**[Signaler un problème](https://github.com/chosen-man/driver-driver/issues/new)** · Précise le GPU, la version d’Android, l’émulateur, le jeu et le nom du fichier. Garde tes codes, données personnelles et fichiers privés pour toi.
