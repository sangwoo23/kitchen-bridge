# Kitchen Bridge

動画やテキストからレシピを作り、冷蔵庫にある食材と作りたい人数に合わせて分量を調整できる日韓バイリンガルの Web アプリです。

[Spring Boot 版（日本語）](https://kitchen-bridge-sw23.onrender.com/?lang=ja) · [한국어](https://kitchen-bridge-sw23.onrender.com/?lang=ko) · [別環境の公開デモ（日本語）](https://kitchen-bridge-recipes.sugarymarshmallow2.chatgpt.site/?lang=ja) · [한국어](https://kitchen-bridge-recipes.sugarymarshmallow2.chatgpt.site/?lang=ko)

**30秒で試す**　「レシピを見る」から人数を2人分から3人分に変更し、パスタが180 gから270 gになることを確認できます。「自分用にコピー」で保存し、編集後は更新履歴から元の内容を新しい版として復元できます。

Spring Boot 版の初回表示には時間がかかる場合があります。デモ用のデータベースには保存期限があります。テストにはサンプルをお使いください。

このブランチでは React + TypeScript の画面を Spring Boot から配信します。ログイン後は PostgreSQL、未ログイン時はブラウザの IndexedDB（レシピ）と localStorage（冷蔵庫）に保存します。公開デモは旧版の別環境（Worker + D1）です。ログインなしでも試せます。データは環境間で同期されません。外部 AI 機能は公開デモには接続していません。

## 冷蔵庫から材料を置き換える

1. Spring Boot 版で「冷蔵庫」にペンネを 250 g 登録します。
2. バジルペーストのパスタを開き、「冷蔵庫の食材で置き換え」からパスタをペンネに変更します。
3. 基本の数量を 180 g、作る人数を 3 にすると、必要量 270 g と不足分 20 g が表示されます。
4. ほかの材料の分量と手順を確認してから保存します。在庫を自動で消費することはありません。

手動の置き換えはログインなしで使えます。AI は許可されたアカウント専用です。冷蔵庫の候補はサーバーが本人の在庫に照合します。適した在庫がないときに限り、別途用意する食材を提示します。どちらも 1 回のリクエストで処理します。

## Spring Boot サーバーのデプロイ

[Render で構成を開く](https://render.com/deploy?repo=https://github.com/sangwoo23/kitchen-bridge/tree/deploy-web) · [構成ファイル](render.yaml)

`deploy-web` ブランチでは React と Spring Boot を 1 つの Docker イメージにまとめます。Render で新規の無料 Web サービスと非公開 PostgreSQL を使用します。認証用の署名キーはデプロイ時に生成します。AI と YouTube の外部呼び出しは初期設定で無効です。自動デプロイも停止しています。

- 起動後は `/api/languages` と `/` を確認します。API テストはビルド中に実行されます。
- [無料プラン](https://render.com/docs/free) のデータベースは作成から 30 日後に期限切れとなります。デモにはサンプルデータを使用してください。長期保存には永続的なデータベースとバックアップが必要です。
- 自分の環境にデプロイする場合は、サービスと DB がいずれも Free であることを確認してください。

## 開発背景

動画や投稿を見ながら料理するとき、材料と分量を探し直したり、作りたい分量に合わせて計算したりするのは手間がかかります。そこで、レシピを保存し、自分の使い方に合わせて編集できる仕組みを考えました。

## 利用の流れ

1. テキストまたはYouTube動画のURLを入力し、材料・分量・調理手順をAIで抽出します。
2. 抽出結果を確認し、自分でレシピ名を付けて保存します。
3. 保存したレシピを検索・編集し、人数に合わせた分量や代替材料の候補を確認します。

AIの抽出や提案はプレビューであり、自動的には保存・適用されません。

## 主な機能

- **レシピの抽出:** 15 分以内の公開 YouTube 動画を Gemini で分析できます。概要欄や貼り付けた字幕・テキストは OpenAI で処理します。
- **名前の指定:** レシピ名はユーザーが決定します。
- **保存・検索・編集:** レシピ名、材料、カテゴリーで検索し、材料や手順を編集できます。
- **分量計算:** 人数または基準材料の分量に合わせて他の材料の分量を計算します。
- **バージョン管理:** 元テキストと初回保存版を保持し、編集・復元時には新しいバージョンを作成します。
- **代替材料の提案:** AIが候補を提示します。適用する材料と分量はユーザーが決めます。
- **匿名利用:** メール登録なしで利用できるAPIを用意しています。メール・パスワードによる登録・ログインも選択可能です。
- **多言語対応:** `Accept-Language`に`ko`・`ja`・`en`を指定し、APIの案内文とAI出力の言語を選択できます。

レシピは登録時の言語のまま保存されます。言語設定を変えても、保存済みの材料名や単位は自動翻訳されません。保存済みレシピのAI翻訳プレビューは別途実行できますが、数値と材料の単位は原文のままです。動画分析では URL を検証してから Gemini に渡し、音声や画面の情報を使って手順をまとめます。字幕全文や動画ファイルは保存しません。

## 技術構成

| 項目 | 使用技術 |
| --- | --- |
| 言語・フレームワーク | Java 21、Spring Boot、Spring Data JPA |
| データベース | PostgreSQL |
| 認証・認可 | Spring Security、JWT、BCrypt、匿名認証 |
| 外部API | OpenAI Responses API、YouTube Data API v3、Gemini API |
| 開発環境 | Maven、Docker Compose、Swagger UI |
| テスト | JUnit、MockMvc、H2 |

```mermaid
flowchart TD
    UI[React] --> API[Spring Boot API]
    API --> DB[(PostgreSQL)]
    API --> AI[OpenAI API]
    API --> YT[YouTube Data API]
    API --> G[Gemini API]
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
| `POST /api/extractions/video` | 公開動画の映像・音声からレシピを抽出 |
| `GET /api/pantry` | 本人の冷蔵庫の一覧 |
| `PUT /api/pantry` | 食材を登録、同名の場合は数量を更新（最大 80 種類） |
| `DELETE /api/pantry/{id}` | 登録した食材を削除 |
| `POST /api/pantry/suggestions` | 手持ちの食材を優先して代替案を提示 |
| `GET /api/languages` | 対応言語一覧 |
| `GET /api/i18n` | 選択言語の表示文言 |

## ローカル実行

Docker Desktopを起動し、`compose.yaml`と`pom.xml`があるプロジェクトフォルダーで設定ファイルを作成します。以下はWindowsのコマンドプロンプト用です。すでに`.env`がある場合は上書きせず、そのファイルを使用します。

```cmd
copy .env.example .env
notepad .env
```

`.env`の `DB_PASSWORD` と 32 バイト以上のランダムな `JWT_SECRET` を別々に設定して保存します。テキスト・概要欄の抽出と食材の提案には `OPENAI_API_KEY` が必要です。YouTube の概要欄や動画情報の取得には `YOUTUBE_API_KEY`、映像・音声の分析にはさらに `GEMINI_API_KEY` を設定します。`AI_ALLOWED_USER_IDS` に許可したユーザー ID だけが AI を利用できます。外部APIの利用には、それぞれの設定・利用枠が必要です。OpenAI APIは利用量に応じた料金が発生する場合があります。APIキーや`.env`はリポジトリへ公開しません。

```cmd
docker compose up --build
```

起動後、ブラウザーで `http://localhost:8080/` を開きます。右上のユーザーアイコンから登録・ログインできます。アクセストークンはメモリのみに保持され、再読み込みまたは1時間の有効期限後は再ログインが必要です。端末内の保存内容は自動移行されません。JWT_SECRET はランダムな32バイト以上の値を使用します。開発時にのみ DOCS_ENABLED=true を指定すると /swagger-ui/index.html を利用できます。

**AI は初期状態で無効です。** 本人のユーザーIDを確認し、AI_ALLOWED_USER_IDS にカンマ区切りで指定します。ログイン後に右上のユーザーアイコンから自分の番号を確認できます。未作成のIDは指定しないでください。設定後にアプリを再起動します。OpenAI には抽出するテキスト・概要欄、または料理名・材料・手順・登録食材を送信します。動画分析を選択すると、公開 URL を Gemini に送ります。無料枠の入出力はレビューや学習に使われる可能性があります。公開前にプロバイダー側の予算と利用枠も設定してください。

### Swagger UIでの操作例（開発環境・許可済みのユーザーのみ）

AI 呼び出しは同一データベース全体で 1 日 2 回までです。日本時間の午前 0 時にリセットされ、再起動しても回数は保持されます。変更には環境変数 `AI_DAILY_LIMIT` を使います。OpenAI または Gemini への送信直前に回数を確保するため、送信後のタイムアウトや失敗も含みます。OpenAI の入力は 1 回 24,000 バイト以内、出力は最大 4,000 トークンです。アプリ内の制限はプロバイダーの請求上限とは別です。

1. 開発用アカウントの ID を `AI_ALLOWED_USER_IDS` に登録し、再起動後に `POST /api/auth/login` でログインします。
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

- この構成の結合テストでは、実際の外部 AI API へのリクエストを行いません。
- JUnit、MockMvc、H2を使ったテストコードを用意しています。その他のAPIやYouTube連携を含め、検証と改善を継続しています。AIの応答は誤る可能性があるため、元の情報との照合が必要です。
- React画面とJava APIを同梱できます。Java と Node.js のテストでは、在庫の優先順位、動画の公開範囲と長さ、分量の再計算などを検証します。PostgreSQL でも別のユーザーのレシピと食材にアクセスできないことを確認しています。
- 初期コードの作成・レビュー・テスト作成・デプロイ準備には生成AIを活用しています。

## 今後の改善

- モバイルアプリ化とログイン後のデータ移行
- 外部APIとPostgreSQLを用いた結合テストの拡充
- 共有されたレシピを別言語で安全に表示する方法の検討
- 匿名利用の認証情報の安全な保存とデータ復旧方法
- 公開環境での利用制限、データベース移行・バックアップ

## Photos

Illustrative images from Unsplash, reused from the previous Kitchen Bridge demo.

- chicken: photo-1532550907401-a500c9a57435
- pasta: photo-1473093295043-cdd812d0e601
- salad: photo-1512621776951-a57141f2eefd
- rice: photo-1512058564366-18510be2db19
- soup: photo-1547592180-85f173990554
- toast: photo-1525351484163-7529414344d8
