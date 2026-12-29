# Android 版 Driver Driver

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · **日本語** · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

エミュレーターで使える GPU ドライバーを探し、GitHub で開発者の更新を追いながら、ゲームごとに動作したバージョンを記録できます。

**[最新の APK をダウンロード](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> バージョン 0.9.3 のメニューは英語です。APK で Driver Driver をインストールし、エミュレーターでは ZIP または ADPKG を選びます。

## ドライバーを変える必要はありますか？

映像や動作に問題がなければ、システムドライバーのままで大丈夫です。テクスチャが消えたりゲームが落ちたりする場合は、別のドライバーで改善することがあります。まず、エミュレーターにドライバーの読み込み機能があるか確認しましょう。Turnip は一部の Qualcomm Adreno GPU 向けです。Mali では Adreno 用のファイルを使わないでください。

## ゲームを 1 本選んで試す

1. GitHub の **Assets** から **.apk** をインストールします。アプリには Android 8 以上が必要です。ドライバーによっては、さらに新しい Android が必要です。root 権限や GitHub アカウントは不要です。
2. 初めてなら **Simple**、複数のバージョンを比較したい場合は **Advanced** を選びます。実際にアプリを操作しながら進めるガイドは、**Skip** でいつでも終了できます。

<img src="../screenshots/guide/modes.png" alt="Simple と Advanced の選択画面" width="640">

3. **Choose a folder** をタップします。Android のファイル選択画面で「ドキュメント」に **Drivers** フォルダーを作成して開き、「このフォルダを使用」→「許可」の順にタップします。
4. GPU の型番と開発者の説明を確認します。対応が不明ならシステムドライバーを使いましょう。対応を確認できたら、ZIP または ADPKG を 1 つダウンロードし、解凍せずに保存します。

<img src="../screenshots/guide/simple-start.png" alt="ドライバーの保存先を選ぶ画面" width="640">

## ドライバーを試し、必要なら元に戻す

ダウンロード後に **Show install steps** をタップします。上級モードでは **My drivers → Install guide** を開きます。 現在のドライバーを控えます。エミュレーターでゲームのグラフィック設定を開き、**GPU ドライバー** または **Driver manager** からファイルを読み込んで選択します。ゲームを再起動し、同じ場面で比べてください。

<img src="../screenshots/guide/install.png" alt="エミュレーターを開く前に保存先とファイル名を確認" width="640">

調子が悪くなったらゲームを閉じ、**システム**、**デフォルト** または以前のドライバーに戻して起動し直します。Android のシステムドライバーは変更されません。

<img src="../screenshots/guide/switch-back.png" alt="前に動作していたドライバーに戻す手順" width="640">

## 開発者の更新をチェックする

**Advanced** でガイドを最後まで進めるか、**Skip** をタップします。**Drivers → Creators → Add own** を開き、説明が表示されたら **Continue** を選びます。GitHub の公開リポジトリの URL または `所有者名/リポジトリ名` を入力し、**Add source** をタップします。**Releases** でドライバー本体を探し、GitHub が自動生成したソースコードのアーカイブは選ばないでください。

**[問題を報告する](https://github.com/chosen-man/driver-driver/issues/new)** · GPU、Android のバージョン、エミュレーター、ゲーム名、ファイル名をお知らせください。認証コード、個人情報、非公開のファイルは含めないでください。
