package cl.rarce.finanzashogar;
import android.app.Activity;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.speech.RecognizerIntent;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
@CapacitorPlugin(name="FinanceCapture")
public class FinanceCapture extends Plugin {
 @PluginMethod public void voice(PluginCall call){
  Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
  i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
  i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,call.getString("language","es-CL"));
  i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,false);
  try{startActivityForResult(call,i,"voiceResult");}catch(Exception e){call.reject("Reconocimiento de voz no disponible");}
 }
 @ActivityCallback private void voiceResult(PluginCall call,ActivityResult result){
  if(call==null)return;
  if(result.getResultCode()!=Activity.RESULT_OK||result.getData()==null){call.reject("Cancelado");return;}
  java.util.ArrayList<String> a=result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
  if(a==null||a.isEmpty()){call.reject("Sin texto");return;}
  JSObject out=new JSObject();out.put("text",a.get(0));call.resolve(out);
 }
 private static void appendRow(StringBuilder out,java.util.ArrayList<com.google.mlkit.vision.text.Text.Line> row){
  row.sort(java.util.Comparator.comparingInt(line->line.getBoundingBox().left));
  for(int i=0;i<row.size();i++){if(i>0)out.append(" ");out.append(row.get(i).getText());}if(!row.isEmpty())out.append("\n");
 }
 @PluginMethod public void ocr(PluginCall call){
  try{
   String data=call.getString("data","");if(data.length()>12000000){call.reject("Imagen demasiado grande");return;}
   byte[] bytes=Base64.decode(data,Base64.DEFAULT);
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
   opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>4500)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;
   android.graphics.Bitmap decoded;
   if("application/pdf".equals(call.getString("mime",""))||call.getString("name","").toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")){
    java.io.File tmp=java.io.File.createTempFile("receipt",".pdf",getContext().getCacheDir());
    try{
     try(java.io.FileOutputStream stream=new java.io.FileOutputStream(tmp)){stream.write(bytes);}
     try(android.os.ParcelFileDescriptor fd=android.os.ParcelFileDescriptor.open(tmp,android.os.ParcelFileDescriptor.MODE_READ_ONLY);android.graphics.pdf.PdfRenderer renderer=new android.graphics.pdf.PdfRenderer(fd)){
      if(renderer.getPageCount()!=1){call.reject("Selecciona un PDF de una sola página");return;}
      try(android.graphics.pdf.PdfRenderer.Page page=renderer.openPage(0)){
       float scale=3500f/Math.max(page.getWidth(),page.getHeight());
       decoded=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(page.getWidth()*scale)),Math.max(1,Math.round(page.getHeight()*scale)),android.graphics.Bitmap.Config.ARGB_8888);
       decoded.eraseColor(android.graphics.Color.WHITE);page.render(decoded,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
      }
     }
    }finally{tmp.delete();}
   }else{
    decoded=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
    if(decoded!=null&&android.os.Build.VERSION.SDK_INT>=24){
     try{android.media.ExifInterface exif=new android.media.ExifInterface(new java.io.ByteArrayInputStream(bytes));int orientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);int angle=orientation==6?90:orientation==3?180:orientation==8?270:0;if(angle!=0){android.graphics.Matrix matrix=new android.graphics.Matrix();matrix.postRotate(angle);android.graphics.Bitmap rotated=android.graphics.Bitmap.createBitmap(decoded,0,0,decoded.getWidth(),decoded.getHeight(),matrix,true);if(rotated!=decoded)decoded.recycle();decoded=rotated;}}catch(Exception ignored){}
    }
   }
   final android.graphics.Bitmap bitmap=decoded;if(bitmap==null){call.reject("Imagen inválida");return;}
   com.google.mlkit.vision.text.TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
   recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(t->{JSObject out=new JSObject();out.put("rawText",t.getText());
    java.util.ArrayList<com.google.mlkit.vision.text.Text.Line> lines=new java.util.ArrayList<>();
    for(com.google.mlkit.vision.text.Text.TextBlock block:t.getTextBlocks())lines.addAll(block.getLines());
    lines.removeIf(line->line.getBoundingBox()==null);
    lines.sort(java.util.Comparator.comparingInt(line->line.getBoundingBox().centerY()));
    StringBuilder ordered=new StringBuilder();
    java.util.ArrayList<com.google.mlkit.vision.text.Text.Line> row=new java.util.ArrayList<>();
    int center=0,height=0;
    for(com.google.mlkit.vision.text.Text.Line line:lines){android.graphics.Rect box=line.getBoundingBox();if(!row.isEmpty()&&Math.abs(box.centerY()-center)>Math.max(5,Math.min(height,box.height())/2)){appendRow(ordered,row);row.clear();}if(row.isEmpty()){center=box.centerY();height=box.height();}row.add(line);}
    appendRow(ordered,row);out.put("text",ordered.length()>0?ordered.toString():t.getText());call.resolve(out);}).addOnFailureListener(e->call.reject("No se pudo reconocer la imagen")).addOnCompleteListener(t->{recognizer.close();bitmap.recycle();});
  }catch(Exception e){call.reject("No se pudo abrir la imagen");}
 }
}
