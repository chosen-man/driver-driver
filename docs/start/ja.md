# Android 版 Driver Driver

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · **日本語** · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

エミュレーターで使える GPU ドライバーを探し、GitHub で開発者の更新を追いながら、ゲームごとに動作したバージョンを記録できます。対応するエミュレーターがあれば、スマートフォン、タブレット、携帯ゲーム機、Android TV で使えます。

**[最新の APK をダウンロード](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> APK で Driver Driver をインストールし、エミュレーターでは ZIP または ADPKG を選びます。

## ドライバーを変える必要はありますか？

映像や動作に問題がなければ、システムドライバーのままで大丈夫です。テクスチャが消えたりゲームが落ちたりする場合は、別のドライバーで改善することがあります。まず、エミュレーターにドライバーの読み込み機能があるか確認しましょう。Turnip は一部の Qualcomm Adreno GPU 向けです。Mali では Adreno 用のファイルを使わないでください。

## ゲームを 1 本選んで試す

1. GitHub の **Assets** から **.apk** をインストールします。アプリには Android 8 以上が必要です。ドライバーによっては、さらに新しい Android が必要です。root 権限や GitHub アカウントは不要です。
2. 地球のアイコンから言語を選びます。初めての方は<strong>シンプル</strong>、複数のバージョンを比較したい方や開発者をフォローしたい方は<strong>詳細</strong>を選んでください。言語は後から <strong>設定 → 外観 → 言語</strong> で変更できます。

<img src="images/ja-mode.png" alt="スマートフォンのモード選択画面" width="210">

<strong>詳細</strong>モードのガイドでは、<strong>開発者</strong>を開き、フォローする開発者を選んで<strong>完了</strong>をタップします。

3. エミュレーターから開けるフォルダーを選びます。Android 10 以降で <strong>ダウンロード → Driver Driver</strong> を選ぶと、開発者別に保存されます。フォルダー選択画面が使える場合は「ドキュメント」にフォルダーを作っても構いません。
4. GPU の型番と開発者の説明を確認します。対応が不明ならシステムドライバーを使いましょう。対応を確認できたら、ZIP または ADPKG を 1 つダウンロードし、解凍せずに保存します。

<img src="images/ja-home.png" alt="携帯ゲーム機で GPU に合わせて絞り込んだ一覧" width="710">

## ドライバーを試し、必要なら元に戻す

ダウンロード後に <strong>インストール手順を表示</strong> をタップします。詳細モードでは <strong>マイドライバー → 導入ガイド</strong> を開きます。現在のドライバーを控えます。エミュレーターでゲームのグラフィック設定を開き、**GPU ドライバー** または **Driver manager** からファイルを読み込んで選択します。ゲームを再起動し、同じ場面で比べてください。

ゲームごとにドライバーを選べない場合は、エミュレーター全体のグラフィック設定を確認してください。ここでの変更はほかのゲームにも影響することがあります。

<img src="images/ja-install.png" alt="エミュレーターを開く前に保存先とファイル名を確認" width="710">

調子が悪くなったらゲームを閉じ、**システム**、**デフォルト** または以前のドライバーに戻して起動し直します。Android のシステムドライバーは変更されません。

<img src="images/ja-recover.png" alt="前に動作していたドライバーに戻す手順" width="710">

## 開発者の更新をチェックする

<strong>詳細</strong> でガイドを最後まで進めるか、<strong>スキップ</strong> をタップします。<strong>ドライバー → 開発者 → 自分で追加</strong> を開き、説明が表示されたら <strong>続ける</strong> を選びます。GitHub の公開リポジトリの URL または `所有者名/リポジトリ名` を入力し、<strong>配布元を追加</strong> をタップします。**Releases** でドライバー本体を探し、GitHub が自動生成したソースコードのアーカイブは選ばないでください。

## [Eden Autopilot（ベータ版）](../eden-preview.md)

<strong>詳細 → ゲーム → Eden Autopilot（ベータ版）</strong>

この機能の利用は任意です。Android 11 以降と Android 向けの標準版 Eden 0.2.1 が必要です。許可すると、Driver Driver がドライバーの ZIP ファイルを検証してコピーします。ゲームごとに使うドライバーは Eden で選択してください。問題があれば虫のアイコンをタップしてください。

<img src="images/ja-autopilot.png" alt="Eden Autopilot（ベータ版） · Autopilot を試す · 今はしない · 問題を報告" width="710">

**[問題を報告する](https://github.com/chosen-man/driver-driver/issues/new)** · GPU、Android のバージョン、エミュレーター、ゲーム名、ファイル名をお知らせください。認証コード、個人情報、非公開のファイルは含めないでください。
