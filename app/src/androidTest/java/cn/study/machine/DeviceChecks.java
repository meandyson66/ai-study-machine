package cn.study.machine;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import java.io.InputStream;
import java.util.concurrent.TimeUnit;

/** Run only on the dedicated test installation. Test records use a temporary database context. */
public class DeviceChecks extends Instrumentation {
    private boolean realModel;
    private boolean cancelModel;
    @Override public void onCreate(Bundle args){super.onCreate(args);realModel=args!=null&&"true".equals(args.getString("realModel"));cancelModel=args!=null&&"true".equals(args.getString("cancelModel"));start();}
    @Override public void onStart(){
        Bundle out=new Bundle();
        try {
            if(realModel){RealModelCheck.run(getTargetContext(),out);finish(Activity.RESULT_OK,out);return;}
            if(cancelModel){RealModelCheck.cancel(getTargetContext(),out);finish(Activity.RESULT_OK,out);return;}
            PolicyChecks.run(getTargetContext(),out);
            Intent launch=new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            long start=android.os.SystemClock.elapsedRealtime();
            Activity a=startActivitySync(launch);
            waitForIdleSync();
            out.putLong("activityReadyMs",android.os.SystemClock.elapsedRealtime()-start);
            if(a.isFinishing())throw new AssertionError("Activity finished unexpectedly");
            out.putString("math",MathTutor.solve("2(x+3)=14").answer());
            if(!"x = 4".equals(out.getString("math")))throw new AssertionError("math");
            android.content.ContextWrapper temporary=new android.content.ContextWrapper(getTargetContext()){
                @Override public java.io.File getDatabasePath(String name){return super.getDatabasePath("instrument-"+name);}
                @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(String name,int mode,android.database.sqlite.SQLiteDatabase.CursorFactory factory,android.database.DatabaseErrorHandler handler){
                    return getBaseContext().openOrCreateDatabase("instrument-"+name,mode,factory,handler);
                }
            };
            Records records=new Records(temporary);
            records.clear(); long id=records.add("2+3","5","有理数运算",0);records.master(id);records.review(id,21000);records.addTime("2026-12-04",4000);records.close();
            records=new Records(temporary);
            if(records.list(true).size()!=1||!records.list(true).get(0).getMastered())throw new AssertionError("database persistence");
            if(records.list(true).get(0).getDue()!=21000||records.time("2026-12-04")!=4000)throw new AssertionError("review date or timer lost");
            records.clear();records.close();out.putString("records","passed");
            TextRecognizer reader=TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
            try {
                String[] files=getContext().getAssets().list("ocr");
                int exact=0;
                for(String filename:files) {
                    try(InputStream stream=getContext().getAssets().open("ocr/"+filename)){
                        Bitmap bitmap=BitmapFactory.decodeStream(stream);
                        String text=String.join("\n",Tasks.await(PrintedPage.read(reader,bitmap),60,TimeUnit.SECONDS));
                        out.putString(filename,text);
                        String expected=filename.substring(3,filename.lastIndexOf('.'));
                        if(text.replaceAll("\\s+","").equals(expected.replaceAll("\\s+","")))exact++;
                        bitmap.recycle();
                    }
                }
                out.putString("exactLines",exact+"/"+files.length);
            }finally{reader.close();}
            runOnMainSync(a::finish);
            finish(Activity.RESULT_OK,out);
        }catch(Throwable e){out.putString("failure",android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,out);}
    }
}
