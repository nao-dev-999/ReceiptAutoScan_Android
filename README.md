# ReceiptAutoScan Android v1.0

## 今回の実装内容
- 自動撮影を廃止し、画面下部の撮影ボタンによる手動撮影に変更
- カメラ画面を全画面表示し、領収書用のガイド枠を表示
- Google ML Kit 日本語OCR
- 撮影画像はキャッシュに一時作成し、OCR完了/失敗後に削除（画像を永続保存しない）
- OCR結果確認画面：取引日、店舗名、金額、勘定科目、支払方法、摘要
- 編集ボタンで入力欄を有効化し、保存/キャンセル
- OCR失敗時は手入力へ切り替え、または再撮影
- Room(SQLite)による端末内永続化
- 重複候補（日付・店舗・金額一致）を警告。ユーザー判断で保存可
- 保存済み一覧、単件編集/削除、チェック選択による複数削除
- CSV：全件/未出力分/期間指定、UTF-8 BOM、SAF保存
- CSV出力後もDBの領収書情報は保持（出力済みフラグのみ更新）

## CSV項目
取引日, 店舗名, 金額, 勘定科目, 支払方法, 摘要

## Android Studioでのビルド
1. ZIPを展開し、Android Studioで `ReceiptAutoScan_Android` フォルダを開く。
2. SDK Platform 35 と対応する Build Tools をインストール。
3. Gradle JDKはAndroid Studio推奨JDKを選択。
4. Gradle Syncを実行（Room依存関係を初回取得するためネット接続が必要）。
5. `app` を実機で起動し、カメラ権限を許可。
6. 実機で撮影/OCR/保存/再起動後のDB保持/CSV各モード/複数削除を確認。

## 注意
この作業環境からGradle配布物の取得先（services.gradle.org）に接続できず、`assembleDebug` は実行できませんでした。ソース更新とZIP作成は行っていますが、コンパイルおよび実機動作は未検証です。Android Studioで同期・ビルド後にエラーが出た場合は、そのログを共有してください。

Gradle wrapperはAGP 8.7.3との互換性を考慮し、Gradle 8.9を指定しています。
