# Wallpaper Moe / ウォールペーパー萌え

[English](README.md) · **日本語** · [简体中文](README.zh-CN.md)

> 画面をつけるたびに、新しい壁紙が待っています ♡ (◕‿◕✿)

[![Android 14+](https://img.shields.io/badge/Android-14%2B-3DDC84?logo=android&logoColor=white)](#インストール)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Wallpaper Moe は自動で切り替わるライブ壁紙です。オンラインのコレクション、端末のフォルダ、またはお気に入りから壁紙を取得します。切り替えは画面が消灯したときに行われます。頻度は「消灯するたび」から「1 日に 1 回まで」の間で選べます。

| きょう | ホーム画面の設定 | ソースを追加 | pixiv | Wallhaven |
| :---: | :---: | :---: | :---: | :---: |
| ![現在の壁紙と履歴が表示された「きょう」画面](fastlane/metadata/android/ja/images/phoneScreenshots/1.png) | ![明るさ、コントラスト、ぼかし、視差効果を設定できるホーム画面の設定](fastlane/metadata/android/ja/images/phoneScreenshots/2.png) | ![追加できるソースの種類の一覧](fastlane/metadata/android/ja/images/phoneScreenshots/3.png) | ![pixiv ソースの設定](fastlane/metadata/android/ja/images/phoneScreenshots/4.png) | ![Wallhaven ソースの設定](fastlane/metadata/android/ja/images/phoneScreenshots/5.png) |

## 機能

- **ホーム画面とロック画面。** 両方の画面で 1 つのソースを使うことも、画面ごとに別のソースと頻度を使うこともできます。明るさ、コントラスト、ぼかしは画面ごとに設定できます。ロックを解除すると、ロック画面の表示からホーム画面の表示へなめらかに変わります。
- **自分で組み立てるソース。** ソースは他のソースを使えます。一度設定したソースをいろいろな場所で使えます。
- **履歴とお気に入り。** 直近 20 枚の壁紙が元のサイズのまま端末に残ります。ハートをタップすると壁紙を残せます。お気に入りは並べ替えできます。
- **ビューア。** 履歴やお気に入りをスワイプとズームで見られます。画像を壁紙に設定、ギャラリーに保存、共有、出典ページを開くことができます。
- **「次の壁紙」タイルとショートカット。** クイック設定にタイルを追加するか、アプリのアイコンを長押しすると、どこからでも壁紙を変更できます。
- **壁紙の色。** 現在の壁紙の色を Android に伝えるので、システムのテーマが壁紙に合わせて変わります。
- **事前に用意。** 画面ごとに、次の 3 枚の壁紙を前もってダウンロードします。そのため、変更はすぐに行われます。
- **従量制でないネットワークのみ。** バックグラウンドのダウンロードは Wi‑Fi を待つことができます。
- **バックアップ。** ソース、設定、お気に入りを 1 つのファイルにエクスポートし、別の端末でインポートできます。

## ソース

| ソース | 内容 |
| --- | --- |
| **組み合わせ** | 2 つ以上のソースを、ランダム、順番、または代替として使います。 |
| **Nekos.best** | 選んだ種類のアニメ作品を、ランダムまたは順番に取得します。 |
| **pixiv** | ランキング、フォロー中の作者、ブックマーク、おすすめ、1 人の作者、タグ検索からイラストを取得します。内容のレベルとアスペクト比を選べます。AI 生成作品は表示しないようにできます。pixiv へのログインが必要です。 |
| **Wallhaven** | wallhaven.cc をキーワード、カテゴリ、健全度、アスペクト比、並び順で検索します。 |
| **Unsplash** | 検索キーワード、または「Wallpapers」トピックから、選んだアスペクト比の写真をランダムに取得します。 |
| **Pandora** | Xiaomi の公開壁紙チャンネルから画像を取得します。 |
| **あとで使う** | 別のソースの壁紙を保存して、オフラインのときも再び使います。 |
| **お気に入り** | ハートを付けた壁紙を、ランダムまたは自分で決めた順番で使います。 |
| **端末のフォルダ** | 端末のフォルダとそのサブフォルダにある画像を使います。 |
| **Picsum** | picsum.photos から写真を、ランダムまたは順番に取得します。 |
| **Bing** | 選んだ解像度で Bing の今日の写真を取得します。 |
| **Wikipedia** | Wikipedia の今日の写真を、新しい順またはランダムに取得します。 |
| **NASA** | NASA Astronomy Picture of the Day を、新しい順またはランダムに取得します。 |
| **Spotlight** | 国を選んで、縦向き、横向き、または両方で Microsoft Spotlight の写真を取得します。 |
| **Google Pixel** | Google Pixel 壁紙コレクションから、1 つのカテゴリまたはすべてのカテゴリの壁紙を取得します。 |
| **OWalls** | OWalls コレクションから明るい写真または暗い写真を取得します。 |
| **Lemmy** | 名前を付けた Lemmy コミュニティから、選んだ並び順と投稿タイプで写真を取得します。 |
| **Pixabay** | Pixabay の写真、イラスト、ベクターを、テキスト、アスペクト比、色、コンテンツタイプで検索します。 |

## インストール

Wallpaper Moe には **Android 14 以降** が必要です。

[![F-Droid で入手](https://f-droid.org/badge/get-it-on-ja.png)](https://f-droid.org/packages/dev.leeeet.wallpapermoe/)

[![Get it on Obtainium](https://github.com/ImranR98/Obtainium/raw/main/assets/graphics/badge_obtainium.png)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22dev.leeeet.wallpapermoe%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FLeeeeT%2FWallpaperMoe%22%2C%22author%22%3A%22LeeeeT%22%2C%22name%22%3A%22Wallpaper%20Moe%22%7D)

1. [GitHub Releases](../../releases) から最新の APK をダウンロードします。
2. インストールします。APK を開いたアプリからのインストールを許可するよう Android に求められることがあります。
3. **きょう** で **Wallpaper Moe を有効にする** をタップします。Android のプレビューで、ホーム画面とロック画面に壁紙を設定します。

## プライバシー

Wallpaper Moe には広告、分析、トラッキングがありません。すべてのデータは端末に残ります。Android のクラウドバックアップにも含まれません。

アプリが接続するのは、設定したソースのプロバイダーだけです。

- Wallhaven へのリクエストには検索条件が含まれます。API キーは NSFW 画像を含む検索のときだけ送信されます。
- pixiv へのリクエストには、作品の種類、検索条件、アカウントのログイントークンが含まれます。トークンは端末だけに保存されます。
- Unsplash へのリクエストには、検索キーワードとアスペクト比が含まれます。
- Nekos.best へのリクエストには作品の種類が含まれます。
- Pandora へのリクエストには、アプリのバージョン、言語、画面の幅、時刻、このインストール用のランダムな識別子が含まれます。
- Picsum、Bing、Wikipedia、NASA、Spotlight、Google Pixel、OWalls、Pixabay へのリクエストには、選んだフィルターが含まれます。Pixabay へのリクエストには検索テキストも含まれます。
- Lemmy へのリクエストには、コミュニティ名、並び順、投稿タイプが含まれ、lemmy.ml インスタンスに送信されます。
- 端末のフォルダのソースは、選んだフォルダだけを読み取ります。

バックアップファイルには Wallhaven API キーと pixiv のログインは含まれません。別の端末にバックアップを読み込んだら、もう一度設定してください。

## 開発者向け

リポジトリには Nix の開発環境があります。

```bash
nix develop --command ./gradlew :app:installDebug
```

デバッグビルドのアプリケーション ID は `dev.leeeet.wallpapermoe.debug` なので、リリースビルドと並べてインストールできます。

ホストの GPU でエミュレータを起動するには:

```bash
nix run .#emulator
```

リリースの手順は [RELEASING.md](RELEASING.md) を参照してください。

## ライセンスとサービス

Wallpaper Moe は [MIT ライセンス](LICENSE) で提供されています。

Wallpaper Moe は wallhaven.cc、pixiv、Unsplash、Nekos.best、Xiaomi とは関係がなく、これらの推奨も受けていません。壁紙の画像には作者とプロバイダーの規約が適用されます。

萌えが好きなすべての人へ、♡ を込めて。(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧
