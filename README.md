# Kitchen Bridge

YouTube動画の説明欄や入力テキストから、レシピを抽出・整理・編集するためのJavaバックエンドAPIです。

現在はSwagger UIを使ってローカルで操作します。Web画面やモバイルアプリは未実装です。

## 開発背景

動画や投稿を見ながら料理するとき、材料と分量を探し直したり、作りたい分量に合わせて計算したりするのは手間がかかります。そこで、レシピを保存し、自分の使い方に合わせて編集できる仕組みを考えました。

## 利用の流れ

1. テキストまたはYouTube動画のURLを入力し、材料・分量・調理手順をAIで抽出します。
2. 抽出結果を確認し、自分でレシピ名を付けて保存します。
3. 保存したレシピを検索・編集し、人数に合わせた分量や代替材料の候補を確認します。

AIの抽出や提案はプレビューであり、自動的には保存・適用されません。

## 主な機能

- **レシピの抽出:** YouTube動画の説明欄、または直接入力した字幕・テキストからAIで抽出します。
- **名前の指定:** レシピ名はユーザーが決定します。
- **保存・検索・編集:** レシピ名、材料、カテゴリーで検索し、材料や手順を編集できます。
- **分量計算:** 人数または基準材料の分量に合わせて他の材料の分量を計算します。
- **バージョン管理:** 元テキストと初回保存版を保持し、編集・復元時には新しいバージョンを作成します。
- **代替材料の提案:** AIが候補を提示します。適用する材料と分量はユーザーが決めます。
- **匿名利用:** メール登録なしで利用できるAPIを用意しています。メール・パスワードによる登録・ログインも選択可能です。
- **多言語対応:** `Accept-Language`に`ko`・`ja`・`en`を指定し、APIの案内文とAI出力の言語を選択できます。

レシピは登録時の言語のまま保存されます。言語設定を変えても、保存済みの材料名や単位は自動翻訳されません。保存済みレシピのAI翻訳プレビューは別途実行できますが、数値と材料の単位は原文のままです。YouTubeの字幕・音声を自動取得する機能はなく、字幕や投稿文はテキストとして入力します。

## 技術構成

| 項目 | 使用技術 |
| --- | --- |
| 言語・フレームワーク | Java 21、Spring Boot、Spring Data JPA |
| データベース | PostgreSQL |
| 認証・認可 | Spring Security、JWT、BCrypt、匿名認証 |
| 外部API | OpenAI Responses API、YouTube Data API v3 |
| 開発環境 | Maven、Docker Compose、Swagger UI |
| テスト | JUnit、MockMvc、H2 |

```mermaid
flowchart TD
    UI[Swagger UI] --> API[Spring Boot API]
    API --> DB[(PostgreSQL)]
    API --> AI[OpenAI API]
    API --> YT[YouTube Data API]
```

## 設計上の工夫

### 元データと編集履歴を分ける

元テキストが入力されている場合はそれを保持し、初回保存版と編集後のバージョンを分けて管理します。過去のバージョンを復元するときも、既存データを上書きせず、新しいバージョンとして保存します。

### 分量が不明な材料を扱う

「少々」のように数値が確認できない材料は、分量を `null` として扱います。分量計算では、数値がある材料だけに比率を適用します。計算結果は保存前に確認できるプレビューです。調理手順の文章中に書かれた数値は、自動では計算し直しません。

### ユーザーごとにデータを分離する

APIは認証済みユーザーとレシピの所有者を確認します。匿名利用ではインストールごとの秘密値を発行し、サーバー側にはそのハッシュを保存します。異なるユーザーは互いのレシピにアクセスできません。

## 主なAPI

| メソッド・パス | 内容 |
| --- | --- |
| `POST /api/auth/guest` | 匿名利用を開始 |
| `POST /api/auth/guest/token` | 匿名利用のアクセストークンを更新 |
| `POST /api/recipes` | レシピを保存 |
| `GET /api/recipes` | レシピの一覧・検索 |
| `GET /api/recipes/{id}` | レシピを取得 |
| `PUT /api/recipes/{id}` | 編集内容を新しいバージョンとして保存 |
| `GET /api/recipes/{id}/versions` | バージョン履歴を取得 |
| `POST /api/recipes/{id}/scale` | 分量計算のプレビュー |
| `POST /api/extractions/text` | 入力テキストからレシピを抽出 |
| `POST /api/extractions/youtube` | YouTube説明欄からレシピを抽出 |
| `POST /api/recipes/{id}/substitutions` | 代替材料を提案 |
| `POST /api/recipes/{id}/translations` | レシピ翻訳のプレビュー |
| `GET /api/languages` | 対応言語一覧 |
| `GET /api/i18n` | 選択言語の表示文言 |

## ローカル実行

Docker Desktopを起動し、`compose.yaml`と`pom.xml`があるプロジェクトフォルダーで設定ファイルを作成します。以下はWindowsのコマンドプロンプト用です。すでに`.env`がある場合は上書きせず、そのファイルを使用します。

```cmd
copy .env.example .env
notepad .env
```

`.env`の `DB_PASSWORD` と `JWT_SECRET` を設定して保存します。AI機能を使用する場合は `OPENAI_API_KEY`、YouTube動画の説明欄を読み込む場合は `YOUTUBE_API_KEY` も設定します。外部APIの利用には、それぞれの設定・利用枠が必要です。OpenAI APIは利用量に応じた料金が発生する場合があります。APIキーや`.env`はリポジトリへ公開しません。

```cmd
docker compose up --build
```

起動後、ブラウザーで `http://localhost:8080/swagger-ui/index.html` を開きます。

### Swagger UIでの操作例

1. `POST /api/auth/guest`で **Try it out** → **Execute** を押し、匿名ユーザーを作成します。
2. 応答の`accessToken`の値をコピーし、画面上部の **Authorize** に入力します。
3. `POST /api/extractions/text`で`Accept-Language`に`ja`を指定し、以下のJSONを送信します。

```json
{
  "text": "鶏もも肉300g、玉ねぎ1個。鶏肉と玉ねぎに火が通るまで炒める。"
}
```

抽出結果を確認後、`POST /api/recipes`から保存できます。テキスト抽出にはOpenAI APIキーと利用枠が必要です。匿名ユーザーを継続して利用する場合、`deviceSecret`を安全に保管し、`POST /api/auth/guest/token`でアクセストークンを再発行します。認証情報はリポジトリへ公開しないでください。

## 自動テスト

DockerでJUnitテストを実行できます。H2とモックを使用し、実際のOpenAI APIは呼び出しません。

```cmd
docker build --target build -t kitchen-bridge-check .
docker run --rm kitchen-bridge-check mvn -B -ntp test
```

## 動作確認と現在の状態

- Dockerでの起動とSwagger UIからの操作を行い、実際のOpenAI APIを使ったテキスト抽出でHTTP 200の応答を確認しました。
- JUnit、MockMvc、H2を使ったテストコードを用意しています。その他のAPIやYouTube連携を含め、検証と改善を継続しています。AIの応答は誤る可能性があるため、元の情報との照合が必要です。
- このリポジトリはバックエンドAPIです。Web・モバイル画面とインターネット公開は今後の課題です。
- 初期コードの作成には生成AIを活用しました。仕様を検討し、コードの理解と動作確認・改善を進めています。

## 今後の改善

- Web画面とモバイル向け画面の実装
- 外部APIとPostgreSQLを用いた結合テストの拡充
- 共有されたレシピを別言語で安全に表示する方法の検討
- 匿名利用の認証情報の安全な保存とデータ復旧方法
- 公開環境での利用制限、データベース移行・バックアップ
