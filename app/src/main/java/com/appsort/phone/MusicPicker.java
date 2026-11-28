package com.appsort.phone;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import java.io.*;
import java.util.*;
import org.json.JSONArray;

public final class MusicPicker extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(state!=null)return;
        boolean photo="photo".equals(getIntent().getAction());
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType(photo?"image/*":"audio/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,!photo);
        try{startActivityForResult(i,1);}catch(ActivityNotFoundException e){finish();}
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null){finish();return;}
        try {
            if("photo".equals(getIntent().getAction())){
                Uri uri=data.getData(); if(uri==null){finish();return;}
                BitmapFactory.Options opts=new BitmapFactory.Options(); opts.inJustDecodeBounds=true;
                try(InputStream stream=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(stream,null,opts);}
                opts.inJustDecodeBounds=false;opts.inSampleSize=1;
                while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>512)opts.inSampleSize*=2;
                try(InputStream stream=getContentResolver().openInputStream(uri)){
                    Bitmap b=BitmapFactory.decodeStream(stream,null,opts);
                    if(b==null)throw new IOException("Unreadable photo");
                    try(FileOutputStream f=openFileOutput("cover.jpg",MODE_PRIVATE)){b.compress(Bitmap.CompressFormat.JPEG,86,f);}
                }
                MusicWidget.refresh(this);
            }else{
                LinkedHashSet<Uri> picks=new LinkedHashSet<>();
                if(data.getClipData()!=null)for(int i=0;i<data.getClipData().getItemCount();i++)picks.add(data.getClipData().getItemAt(i).getUri());
                else if(data.getData()!=null)picks.add(data.getData());
                JSONArray songs=new JSONArray();
                for(Uri uri:picks){getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);songs.put(uri.toString());}
                if(songs.length()>0){
                    getSharedPreferences("music",0).edit().putString("songs",songs.toString()).putInt("index",0).apply();
                    startForegroundService(new Intent(this,MusicService.class).setAction("start"));
                }
            }
        }catch(Exception e){Toast.makeText(this,"Could not open that file",Toast.LENGTH_LONG).show();}
        finish();
    }
}
