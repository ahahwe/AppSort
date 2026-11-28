package com.appsort.phone;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
public final class IconLaunch extends Activity {
    @Override public void onCreate(Bundle state){super.onCreate(state);
        try{String pkg=getIntent().getStringExtra("target");Intent next=pkg==null?null:getPackageManager().getLaunchIntentForPackage(pkg);
            if(next==null)throw new IllegalStateException();startActivity(next);
        }catch(RuntimeException e){Toast.makeText(this,"App unavailable",Toast.LENGTH_SHORT).show();}finish();
    }
}
