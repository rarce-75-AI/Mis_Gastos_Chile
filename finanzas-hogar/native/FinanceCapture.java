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
 @PluginMethod public void ocr(PluginCall call){
  try{
   String data=call.getString("data","");if(data.length()>12000000){call.reject("Imagen demasiado grande");return;}
   byte[] bytes=Base64.decode(data,Base64.DEFAULT);
   BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
   opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>3000)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;
   android.graphics.Bitmap bitmap=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);if(bitmap==null){call.reject("Imagen inválida");return;}
   com.google.mlkit.vision.text.TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
   recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(t->{JSObject out=new JSObject();out.put("text",t.getText());call.resolve(out);}).addOnFailureListener(e->call.reject("No se pudo reconocer la imagen")).addOnCompleteListener(t->{recognizer.close();bitmap.recycle();});
  }catch(Exception e){call.reject("No se pudo abrir la imagen");}
 }
}
