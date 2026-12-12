package com.example.receiptscan;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import java.io.*;
import java.text.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

public class MainActivity extends AppCompatActivity {
    private static final int REQ_CAMERA=31, REQ_CSV=42;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private ReceiptDatabase db;
    private TextRecognizer recognizer;
    private PreviewView preview;
    private ImageCapture imageCapture;
    private FrameLayout cameraRoot;
    private TextView cameraStatus;
    private LinearLayout homeRoot, listRoot;
    private EditText dateField, storeField, amountField, categoryField, paymentField, purposeField;
    private Button saveButton, editButton;
    private boolean editMode=true;
    private ReceiptEntity draft;
    private String exportMode="all", exportStart="", exportEnd="";
    private final Set<Long> checkedIds=new HashSet<>();
    private final Map<Long,CheckBox> rowChecks=new HashMap<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(
          View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|
          View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|
          View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        db=ReceiptDatabase.get(this);
        recognizer=TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build());
        showHome();
    }
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(dp(16),dp(12),dp(16),dp(12));return l;}
    private Button button(String text, Runnable action){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());return b;}
    private EditText edit(LinearLayout root,String hint,String value){EditText e=new EditText(this);e.setSingleLine(false);e.setHint(hint);e.setText(value==null?"":value);root.addView(e);return e;}
    private void showHome(){
        ScrollView scroll=new ScrollView(this);homeRoot=column();scroll.addView(homeRoot);
        TextView title=new TextView(this);title.setText("領収書管理");title.setTextSize(24);homeRoot.addView(title);
        homeRoot.addView(button("領収書を撮影",this::showCamera));
        homeRoot.addView(button("CSVを書き出す",()->chooseExport()));
        homeRoot.addView(button("選択した領収書を削除",this::deleteChecked));
        TextView note=new TextView(this);note.setText("撮影画像はOCR処理後に削除されます。");homeRoot.addView(note);
        listRoot=new LinearLayout(this);listRoot.setOrientation(LinearLayout.VERTICAL);homeRoot.addView(listRoot);
        setContentView(scroll);refreshRecords();
    }
    private void refreshRecords(){
        if(listRoot==null)return; listRoot.removeAllViews();rowChecks.clear();
        io.execute(()->{List<ReceiptEntity> rows=db.dao().all();runOnUiThread(()->{
            TextView head=new TextView(this);head.setText("保存済み "+rows.size()+" 件（チェックして複数削除）");head.setTextSize(18);listRoot.addView(head);
            for(ReceiptEntity r:rows){
                LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
                CheckBox cb=new CheckBox(this);cb.setChecked(checkedIds.contains(r.id));cb.setOnCheckedChangeListener((v,c)->{if(c)checkedIds.add(r.id);else checkedIds.remove(r.id);});line.addView(cb);
                TextView label=new TextView(this);label.setText(r.date+" | "+r.store+" | "+r.amount+"円\n"+r.category+" / "+r.payment);label.setPadding(dp(8),dp(8),dp(8),dp(8));line.addView(label,new LinearLayout.LayoutParams(0,-2,1));
                label.setOnClickListener(v->showRecord(r));listRoot.addView(line);
                View sep=new View(this);sep.setBackgroundColor(0xffdddddd);listRoot.addView(sep,new LinearLayout.LayoutParams(-1,dp(1)));
                rowChecks.put(r.id,cb);
            }
        });});
    }
    private void deleteChecked(){
        if(checkedIds.isEmpty()){toast("削除する行を選択してください");return;}
        new AlertDialog.Builder(this).setTitle("削除確認").setMessage(checkedIds.size()+"件を削除しますか？")
          .setNegativeButton("キャンセル",null).setPositiveButton("削除",(d,w)->{List<Long> ids=new ArrayList<>(checkedIds);io.execute(()->{for(long id:ids)db.dao().deleteById(id);checkedIds.clear();runOnUiThread(this::refreshRecords);});}).show();
    }
    private void showRecord(ReceiptEntity r){
        draft=new ReceiptEntity();draft.id=r.id;draft.date=r.date;draft.store=r.store;draft.amount=r.amount;draft.category=r.category;draft.payment=r.payment;draft.purpose=r.purpose;draft.exported=r.exported;
        showEditor(false);
    }
    private void showCamera(){
        cameraRoot=new FrameLayout(this);preview=new PreviewView(this);preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);cameraRoot.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        GuideView guide=new GuideView(this);cameraRoot.addView(guide,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);controls.setGravity(Gravity.CENTER_HORIZONTAL);controls.setPadding(dp(12),dp(8),dp(12),dp(20));
        cameraStatus=new TextView(this);cameraStatus.setTextColor(Color.WHITE);cameraStatus.setText("領収書をガイド枠に合わせてください");cameraStatus.setShadowLayer(4,1,1,Color.BLACK);controls.addView(cameraStatus);
        Button shutter=button("● 撮影",this::capture);shutter.setTextSize(22);controls.addView(shutter);
        controls.addView(button("戻る",this::showHome));
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);cameraRoot.addView(controls,cp);
        setContentView(cameraRoot);
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)bindCamera();
        else ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.CAMERA},REQ_CAMERA);
    }
    private void bindCamera(){
        ListenableFuture<ProcessCameraProvider> future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{try{ProcessCameraProvider provider=future.get();Preview p=new Preview.Builder().build();p.setSurfaceProvider(preview.getSurfaceProvider());
          imageCapture=new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build();provider.unbindAll();provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,p,imageCapture);
        }catch(Exception e){toast("カメラ起動失敗: "+e.getMessage());}},ContextCompat.getMainExecutor(this));
    }
    private void capture(){
        if(imageCapture==null){toast("カメラ準備中です");return;}
        File temp=new File(getCacheDir(),"receipt_ocr_"+System.currentTimeMillis()+".jpg");
        ImageCapture.OutputFileOptions opts=new ImageCapture.OutputFileOptions.Builder(temp).build();
        cameraStatus.setText("撮影・OCR中…");
        imageCapture.takePicture(opts,ContextCompat.getMainExecutor(this),new ImageCapture.OnImageSavedCallback(){
          public void onImageSaved(@NonNull ImageCapture.OutputFileResults result){
            try{InputImage image=InputImage.fromFilePath(MainActivity.this,Uri.fromFile(temp));
              recognizer.process(image).addOnSuccessListener(text->{draft=parse(text.getText());temp.delete();showEditor(true);})
                .addOnFailureListener(e->{temp.delete();new AlertDialog.Builder(MainActivity.this).setMessage("OCRに失敗しました。手入力で登録しますか？").setPositiveButton("手入力",(d,w)->{draft=new ReceiptEntity();draft.date=today();showEditor(true);}).setNegativeButton("再撮影",(d,w)->showCamera()).show();});
            }catch(Exception e){temp.delete();toast("画像処理失敗: "+e.getMessage());}
          }
          public void onError(@NonNull ImageCaptureException e){temp.delete();toast("撮影失敗: "+e.getMessage());}
        });
    }
    private ReceiptEntity parse(String raw){
        ReceiptEntity r=new ReceiptEntity();r.date=today();r.purpose=raw==null?"":raw.trim();
        Matcher dm=Pattern.compile("(20\\d{2})\\s*[年./-]\\s*(\\d{1,2})\\s*[月./-]\\s*(\\d{1,2})\\s*日?").matcher(r.purpose);
        if(dm.find())r.date=String.format(Locale.JAPAN,"%04d-%02d-%02d",Integer.parseInt(dm.group(1)),Integer.parseInt(dm.group(2)),Integer.parseInt(dm.group(3)));
        long best=-1;Pattern money=Pattern.compile("(?:合計|総額|お支払|領収|税込|TOTAL|Total)?[^\\d]{0,8}([\\d,]{2,})\\s*円?");
        for(String line:r.purpose.split("\\n")){Matcher m=money.matcher(line);while(m.find())try{long n=Long.parseLong(m.group(1).replace(",",""));if(n>best&&n<100000000)best=n;}catch(Exception ignored){}}
        if(best>=0)r.amount=String.valueOf(best);
        for(String line:r.purpose.split("\\n")){String t=line.trim();if(t.length()<2||t.length()>50||t.matches(".*\\d{2,}.*")||t.contains("領収")||t.contains("合計")||t.contains("税込"))continue;if(t.matches(".*[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}A-Za-z].*")){r.store=t;break;}}
        String s=r.purpose;
        if(s.matches("(?s).*(Suica|PASMO|交通系|ICカード).*"))r.payment="交通系IC";
        else if(s.matches("(?s).*(クレジット|VISA|Mastercard|JCB|AMEX).*"))r.payment="クレジットカード";
        else if(s.matches("(?s).*(PayPay|楽天ペイ|QR決済).*"))r.payment="QR決済";
        else if(s.contains("現金"))r.payment="現金";
        if(s.matches("(?s).*(スーパー|食品|食料品|弁当).*"))r.category="食費";
        else if(s.matches("(?s).*(電車|バス|タクシー|交通).*"))r.category="旅費交通費";
        else if(s.matches("(?s).*(文具|書籍|コピー).*"))r.category="消耗品費";
        else r.category="未分類";
        return r;
    }
    private String today(){return new SimpleDateFormat("yyyy-MM-dd",Locale.JAPAN).format(new Date());}
    private void showEditor(boolean fresh){
        ScrollView sc=new ScrollView(this);LinearLayout root=column();sc.addView(root);
        TextView title=new TextView(this);title.setText(fresh?"OCR結果の確認":"領収書の編集");title.setTextSize(22);root.addView(title);
        dateField=edit(root,"取引日（YYYY-MM-DD）",draft.date);storeField=edit(root,"店舗名",draft.store);amountField=edit(root,"金額（円）",draft.amount);
        categoryField=edit(root,"勘定科目",draft.category);paymentField=edit(root,"支払方法",draft.payment);purposeField=edit(root,"摘要・用途",draft.purpose);
        setFieldsEnabled(editMode);
        editButton=button("編集",()->{editMode=!editMode;setFieldsEnabled(editMode);editButton.setText(editMode?"編集完了":"編集");});root.addView(editButton);
        saveButton=button("保存",()->saveDraft(fresh));root.addView(saveButton);
        root.addView(button("キャンセル（保存せず戻る）",()->showHome()));
        if(!fresh&&draft.id>0)root.addView(button("このレコードを削除",()->new AlertDialog.Builder(this).setMessage("削除しますか？").setNegativeButton("戻る",null).setPositiveButton("削除",(d,w)->{io.execute(()->db.dao().deleteById(draft.id));showHome();}).show()));
        editMode=false;setFieldsEnabled(false);editButton.setText("編集");setContentView(sc);
    }
    private void setFieldsEnabled(boolean enabled){if(dateField!=null){dateField.setEnabled(enabled);storeField.setEnabled(enabled);amountField.setEnabled(enabled);categoryField.setEnabled(enabled);paymentField.setEnabled(enabled);purposeField.setEnabled(enabled);}}
    private void saveDraft(boolean fresh){
        draft.date=dateField.getText().toString().trim();draft.store=storeField.getText().toString().trim();draft.amount=amountField.getText().toString().trim();
        draft.category=categoryField.getText().toString().trim();draft.payment=paymentField.getText().toString().trim();draft.purpose=purposeField.getText().toString().trim();
        if(draft.date.isEmpty()||draft.amount.isEmpty()){toast("取引日と金額を入力してください");return;}
        io.execute(()->{
          List<ReceiptEntity> all=db.dao().all();ReceiptEntity duplicate=null;
          for(ReceiptEntity x:all)if(x.id!=draft.id&&x.date.equals(draft.date)&&x.amount.equals(draft.amount)&&x.store.equals(draft.store)){duplicate=x;break;}
          ReceiptEntity dup=duplicate;
          runOnUiThread(()->{
            if(dup!=null)new AlertDialog.Builder(this).setTitle("重複の可能性").setMessage("同じ日付・店舗・金額のデータがあります。それでも保存しますか？").setNegativeButton("戻る",null).setPositiveButton("保存",(d,w)->persistDraft(fresh)).show();
            else persistDraft(fresh);
          });
        });
    }
    private void persistDraft(boolean fresh){io.execute(()->{if(draft.id==0)db.dao().insert(draft);else db.dao().update(draft);runOnUiThread(()->{toast("保存しました");showHome();});});}
    private void showExportDateDialog(){
        LinearLayout box=column();EditText start=edit(box,"開始日 YYYY-MM-DD","");EditText end=edit(box,"終了日 YYYY-MM-DD","");
        new AlertDialog.Builder(this).setTitle("期間指定CSV").setView(box).setNegativeButton("キャンセル",null).setPositiveButton("次へ",(d,w)->{exportStart=start.getText().toString().trim();exportEnd=end.getText().toString().trim();exportMode="period";createCsv();}).show();
    }
    private void chooseExport(){new AlertDialog.Builder(this).setTitle("CSV出力対象").setItems(new String[]{"全件","未出力分","期間指定"},(d,w)->{if(w==0){exportMode="all";createCsv();}else if(w==1){exportMode="unexported";createCsv();}else showExportDateDialog();}).show();}
    private void createCsv(){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/csv");i.putExtra(Intent.EXTRA_TITLE,"receipts_"+new SimpleDateFormat("yyyyMMdd_HHmmss",Locale.JAPAN).format(new Date())+".csv");startActivityForResult(i,REQ_CSV);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=REQ_CSV||result!=RESULT_OK||data==null)return;Uri uri=data.getData();io.execute(()->{List<ReceiptEntity> all=db.dao().all();List<ReceiptEntity> chosen=new ArrayList<>();for(ReceiptEntity r:all){boolean ok=exportMode.equals("all")||(exportMode.equals("unexported")&&!r.exported)||(exportMode.equals("period")&&r.date.compareTo(exportStart)>=0&&r.date.compareTo(exportEnd)<=0);if(ok)chosen.add(r);}
        try(OutputStream os=getContentResolver().openOutputStream(uri);Writer w=new OutputStreamWriter(os,java.nio.charset.StandardCharsets.UTF_8)){w.write("\uFEFF取引日,店舗名,金額,勘定科目,支払方法,摘要\n");for(ReceiptEntity r:chosen)w.write(csv(r.date)+","+csv(r.store)+","+csv(r.amount)+","+csv(r.category)+","+csv(r.payment)+","+csv(r.purpose)+"\n");w.flush();for(ReceiptEntity r:chosen)r.exported=true;db.dao().updateAll(chosen);runOnUiThread(()->toast("CSV出力完了: "+chosen.size()+"件（データは保持されています）"));}catch(Exception e){runOnUiThread(()->toast("CSV出力失敗: "+e.getMessage()));}});
    }
    private String csv(String s){return "\""+(s==null?"":s).replace("\"","\"\"")+"\"";}
    private void toast(String s){runOnUiThread(()->Toast.makeText(this,s,Toast.LENGTH_LONG).show());}
    @Override public void onRequestPermissionsResult(int request,@NonNull String[] permissions,@NonNull int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==REQ_CAMERA&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)bindCamera();else{toast("カメラ権限が必要です");showHome();}}
    @Override protected void onDestroy(){super.onDestroy();io.shutdown();recognizer.close();}
    private class GuideView extends View{
      Paint p=new Paint(3);GuideView(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
      @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();float left=w*.09f,right=w*.91f,top=h*.18f,bottom=h*.72f;
        p.setColor(0xAA000000);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));c.drawRoundRect(left,top,right,bottom,dp(14),dp(14),p);
        p.setColor(Color.WHITE);p.setStrokeWidth(dp(4));float len=dp(28);for(float x:new float[]{left,right})for(float y:new float[]{top,bottom}){float sx=x==left?1:-1,sy=y==top?1:-1;c.drawLine(x,y,x+sx*len,y,p);c.drawLine(x,y,x,y+sy*len,p);}
        p.setStyle(Paint.Style.FILL);p.setTextSize(dp(14));p.setColor(Color.WHITE);p.setShadowLayer(4,1,1,Color.BLACK);c.drawText("領収書を枠内に",left,top-dp(12),p);p.clearShadowLayer();
      }
    }
}
