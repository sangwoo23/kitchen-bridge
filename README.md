# Kitchen Bridge

動画やメモからレシピを整理し、作りたい人数と冷蔵庫の食材に合わせて分量を調整できる、日本語・韓国語対応の Web アプリです。

**[日本語で試す](https://kitchen-bridge-sw23.onrender.com/?lang=ja) · [한국어로 사용하기](https://kitchen-bridge-sw23.onrender.com/?lang=ko) · [公開版のソースコード](https://github.com/sangwoo23/kitchen-bridge/tree/deploy-web)**

公開中の Web 版は `deploy-web` ブランチにあります。`main` には開発初期のバックエンドを残しています。以下は公開版の機能と設計です。

## ログインなしで試す

2 人分のパスタを 3 人分に増やすとき、手元のペンネ 250 g で足りるでしょうか。

1. 「冷蔵庫」にペンネを 250 g 登録します。
2. 「バジルペーストのパスタ」を開き、「冷蔵庫の食材で置き換え」を選びます。
3. パスタをペンネに変え、基本の数量を 180 g、作る人数を 3 にします。
4. **必要量 270 g、不足分 20 g** が表示されます。バジルペーストも 60 g から 90 g に変わります。

分量を試すだけでは元のレシピや在庫は変わりません。内容を確認した後、自分のレシピとして保存できます。

> 初回表示に時間がかかる場合があります。未ログイン時はブラウザに、ログイン時はアカウント別に PostgreSQL に保存します。デモ用サーバーには保存期限があるため、重要なデータは手元にも保管してください。

## 主な機能

- **取り込み**　レシピの文章を貼り付けて編集できます。AI を使う場合は、テキストや YouTube の概要欄からの抽出と、15 分以内の公開動画の映像・音声分析を選べます。
- **食材の置き換え**　手動で選ぶか、AI に候補を依頼します。冷蔵庫にある食材を優先し、適した候補がないときだけ、別途用意する食材を提案します。
- **分量の計算**　人数または材料一つの分量を基準に全体を再計算します。「少々」など数量が不明なものは数値に置き換えません。
- **検索と履歴**　料理名・食材・カテゴリーから検索できます。過去のレシピを復元した場合も新しい版として保存し、編集履歴を残します。

AI 機能は許可したアカウントに限定しています。抽出結果や提案は下書きとして表示し、利用者が確認してから反映します。

## バックエンドの設計

| 課題 | 実装 |
| --- | --- |
| 別の画面から古い内容を保存してしまう | [レシピの更新処理](https://github.com/sangwoo23/kitchen-bridge/blob/deploy-web/src/main/java/com/kitchenbridge/recipe/RecipeService.java)で行をロックし、編集開始時の版番号と現在の版番号を照合します。一致しない場合は HTTP 409 を返します。 |
| 同じ食材が重複登録される | [冷蔵庫のデータ管理](https://github.com/sangwoo23/kitchen-bridge/blob/deploy-web/src/main/java/com/kitchenbridge/ai/PantryStore.java)で全角・半角や空白の違いを正規化し、所有者と正規化した食材名の組に一意制約を設けています。 |
| AI が在庫にないものを手持ちの食材として扱う | [代替候補の検証](https://github.com/sangwoo23/kitchen-bridge/blob/deploy-web/src/main/java/com/kitchenbridge/ai/PantrySuggestions.java)で、本人の在庫リストにある候補だけに在庫 ID を割り当てます。 |
| 同時リクエストで AI の利用上限を超える | [利用回数の管理](https://github.com/sangwoo23/kitchen-bridge/blob/deploy-web/src/main/java/com/kitchenbridge/ai/AiCallBudget.java)では外部 API の呼び出し前に、日次上限を条件とする SQL で利用回数を更新します。 |

## 技術構成とテスト

- **サーバー**　Java 21、Spring Boot、Spring Security、Spring Data JPA、PostgreSQL
- **フロントエンド**　React、TypeScript、Vite
- **外部サービス**　YouTube Data API v3、Gemini API、OpenAI Responses API
- **実行環境**　Docker、Docker Compose、Render

[公開版の検証時点](https://github.com/sangwoo23/kitchen-bridge/commit/d004cfc3a87d2523a20b341881da3e478419fc3c)で、サーバー側 21 件、Web 画面側 13 件の自動テストが通過しました。外部 AI の応答にはモックを使い、PostgreSQL では別のアカウントからのデータ参照や削除ができないことも確認しました。

[サーバーのテスト](https://github.com/sangwoo23/kitchen-bridge/tree/deploy-web/src/test/java/com/kitchenbridge) · [Web の計算テスト](https://github.com/sangwoo23/kitchen-bridge/blob/deploy-web/web/fridge.test.mjs)

## 公開版をローカルで動かす

Docker と Git を用意し、新しい作業ディレクトリで実行します。

```sh
git clone --branch deploy-web --single-branch https://github.com/sangwoo23/kitchen-bridge.git
cd kitchen-bridge
cp .env.example .env
```

`.env` に `DB_PASSWORD` と、別途生成した 32 バイト以上のランダムな `JWT_SECRET` を設定します。`docker compose up --build` を実行し、[ローカルの Web 画面](http://localhost:8080/)を開きます。手動での登録・検索・分量調整に外部 API キーは不要です。

[連携設定・API 一覧・開発手順](https://github.com/sangwoo23/kitchen-bridge/blob/deploy-web/README.md)

個人開発プロジェクトです。実装、コードレビュー、テスト作成、デプロイに生成 AI を活用しています。
