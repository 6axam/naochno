package ua.naochno.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Periodic, network-constrained check; installation remains in AppUpdater. */
public final class UpdateCheckService extends JobService {
    private static final int JOB_ID=7101, NOTIFICATION_ID=7101;
    private static final String CHANNEL="app_updates";
    private static final String API="https://api.github.com/repos/6axam/naochno/releases/latest";
    private volatile boolean stopped;

    static void schedule(Context context){
        JobScheduler scheduler=(JobScheduler)context.getSystemService(JOB_SCHEDULER_SERVICE);
        for(JobInfo pending:scheduler.getAllPendingJobs())
            if(pending.getId()==JOB_ID)return;
        scheduler.schedule(new JobInfo.Builder(JOB_ID,new ComponentName(context,UpdateCheckService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(12L*60*60*1000).setPersisted(true).build());
    }

    @Override public boolean onStartJob(JobParameters params){
        stopped=false;
        new Thread(()->{
            try{check();}catch(Exception e){Log.w("NaochnoUpdate","Background update check failed",e);}
            if(!stopped)jobFinished(params,false);
        },"naochno-background-update").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){stopped=true;return true;}

    private void check() throws Exception {
        HttpURLConnection connection=(HttpURLConnection)new URL(API).openConnection();
        try{
            connection.setConnectTimeout(12000);connection.setReadTimeout(12000);
            connection.setRequestProperty("Accept","application/vnd.github+json");
            connection.setRequestProperty("User-Agent","Naochno-Android");
            if(connection.getResponseCode()!=200)throw new Exception("GitHub HTTP "+connection.getResponseCode());
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream input=connection.getInputStream()){
                byte[] buffer=new byte[8192];int count,total=0;
                while((count=input.read(buffer))!=-1){total+=count;if(total>1024*1024)throw new Exception("response too large");out.write(buffer,0,count);}
            }
            JSONObject release=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            String tag=release.getString("tag_name"), version=tag.startsWith("v")?tag.substring(1):tag;
            String current=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
            if(AppUpdater.compareVersions(version,current)<=0)return;
            String name="naochno-"+version+".apk", url="https://github.com/6axam/naochno/releases/download/"+tag+"/"+name;
            JSONArray assets=release.getJSONArray("assets");boolean found=false;
            for(int i=0;i<assets.length();i++){
                JSONObject asset=assets.getJSONObject(i);long size=asset.optLong("size",0);
                if(name.equals(asset.optString("name"))&&url.equals(asset.optString("browser_download_url"))&&size>0&&size<=100L*1024*1024&&asset.optString("digest","").matches("sha256:[a-fA-F0-9]{64}")){found=true;break;}
            }
            if(!found||stopped)return;
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
            if(version.equals(getSharedPreferences("update_notifications",MODE_PRIVATE).getString("last_version","")))return;
            NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Оновлення",NotificationManager.IMPORTANCE_DEFAULT));
            Intent intent=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pending=PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0));
            Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
            Notification notification=builder.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("Доступне оновлення «Наочно»")
                    .setContentText("Версія "+version+" готова до завантаження. Натисніть, щоб оновити.")
                    .setContentIntent(pending).setAutoCancel(true).build();
            manager.notify(NOTIFICATION_ID,notification);
            getSharedPreferences("update_notifications",MODE_PRIVATE).edit().putString("last_version",version).apply();
        }finally{connection.disconnect();}
    }
}
