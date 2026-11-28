package ua.naochno.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/** Checks official GitHub releases; Android still asks the user to approve installation. */
final class AppUpdater {
    private static final String API="https://api.github.com/repos/6axam/naochno/releases/latest";
    private static final String BASE="https://github.com/6axam/naochno/releases/download/";
    private static final long MAX_SIZE=100L*1024*1024;
    private final Activity activity;
    private volatile boolean busy;
    private boolean awaitingSettings;
    private String readyVersion;
    AppUpdater(Activity activity){this.activity=activity;}
    static int compareVersions(String left,String right){
        if(!left.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")||!right.matches("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}"))throw new IllegalArgumentException("version");
        String[] a=left.split("\\."),b=right.split("\\.");
        for(int i=0;i<3;i++){int d=Integer.compare(Integer.parseInt(a[i]),Integer.parseInt(b[i]));if(d!=0)return d;}return 0;
    }
    private boolean active(){return !activity.isFinishing()&&!activity.isDestroyed();}
    private void message(String title,String message){if(active())new AlertDialog.Builder(activity).setTitle(title).setMessage(message).setPositiveButton("Зрозуміло",null).show();}
    void check(boolean manual){
        if(busy){if(manual)Toast.makeText(activity,"Перевірка вже триває",Toast.LENGTH_SHORT).show();return;}
        busy=true;if(manual)Toast.makeText(activity,"Перевіряємо оновлення…",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            HttpURLConnection conn=null;
            try{
                conn=(HttpURLConnection)new URL(API).openConnection();conn.setConnectTimeout(12000);conn.setReadTimeout(12000);conn.setRequestProperty("Accept","application/vnd.github+json");conn.setRequestProperty("User-Agent","Naochno-Android");
                if(conn.getResponseCode()!=200)throw new Exception("GitHub HTTP "+conn.getResponseCode());
                byte[] bytes;try(InputStream input=conn.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                    byte[] chunk=new byte[8192];int n,total=0;while((n=input.read(chunk))!=-1){total+=n;if(total>1024*1024)throw new Exception("response too large");out.write(chunk,0,n);}bytes=out.toByteArray();}
                JSONObject release=new JSONObject(new String(bytes,java.nio.charset.StandardCharsets.UTF_8));String tag=release.getString("tag_name"),version=tag.startsWith("v")?tag.substring(1):tag;
                String current=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName;
                if(compareVersions(version,current)<=0){activity.runOnUiThread(()->{busy=false;if(manual)message("Оновлення","У вас встановлена актуальна версія "+current+".");});return;}
                JSONArray assets=release.getJSONArray("assets");String expectedName="naochno-"+version+".apk",expectedUrl=BASE+tag+"/"+expectedName;JSONObject apk=null;
                for(int i=0;i<assets.length();i++){JSONObject item=assets.getJSONObject(i);if(expectedName.equals(item.optString("name"))&&expectedUrl.equals(item.optString("browser_download_url"))){apk=item;break;}}
                if(apk==null)throw new Exception("APK missing");
                String digest=apk.optString("digest","");long size=apk.optLong("size",0);
                if(!digest.matches("sha256:[a-fA-F0-9]{64}")||size<=0||size>MAX_SIZE)throw new Exception("invalid APK metadata");
                final String sha=digest.substring(7).toLowerCase(Locale.ROOT);final long length=size;
                activity.runOnUiThread(()->{busy=false;if(active())new AlertDialog.Builder(activity).setTitle("Доступне оновлення "+version).setMessage("Завантажити нову версію з GitHub? Після завантаження Android попросить підтвердити встановлення.").setNegativeButton("Пізніше",null).setPositiveButton("Завантажити",(d,w)->download(version,expectedUrl,sha,length)).show();});
            }catch(Exception e){activity.runOnUiThread(()->{busy=false;if(manual)message("Не вдалося перевірити оновлення","Перевірте інтернет-з’єднання та спробуйте ще раз.");});}
            finally{if(conn!=null)conn.disconnect();}
        },"naochno-update-check").start();
    }
    private void download(String version,String url,String expectedHash,long expectedSize){
        if(busy)return;busy=true;Toast.makeText(activity,"Завантажуємо оновлення…",Toast.LENGTH_LONG).show();
        new Thread(()->{
            File tmp=new File(activity.getCacheDir(),"update-download.apk"),apk=new File(activity.getCacheDir(),"update.apk");HttpURLConnection conn=null;
            try{
                conn=(HttpURLConnection)new URL(url).openConnection();if(Build.VERSION.SDK_INT<24)((javax.net.ssl.HttpsURLConnection)conn).setSSLSocketFactory(legacyTls());conn.setConnectTimeout(15000);conn.setReadTimeout(30000);conn.setRequestProperty("User-Agent","Naochno-Android");
                if(conn.getResponseCode()!=200||!"https".equals(conn.getURL().getProtocol()))throw new Exception("download failed");
                MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0;
                try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){total+=n;if(total>expectedSize||total>MAX_SIZE)throw new Exception("size");digest.update(buf,0,n);out.write(buf,0,n);}}
                StringBuilder hex=new StringBuilder();for(byte v:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",v&255));
                if(total!=expectedSize||!expectedHash.equals(hex.toString()))throw new Exception("checksum");
                android.content.pm.PackageInfo info=activity.getPackageManager().getPackageArchiveInfo(tmp.getAbsolutePath(),0);
                if(info==null||!activity.getPackageName().equals(info.packageName)||!version.equals(info.versionName))throw new Exception("package");
                if(apk.exists()&&!apk.delete())throw new Exception("old apk");if(!tmp.renameTo(apk))throw new Exception("rename");
                activity.runOnUiThread(()->{busy=false;readyVersion=version;if(active())new AlertDialog.Builder(activity).setTitle("Оновлення завантажено").setMessage("Встановити версію "+version+"?").setNegativeButton("Пізніше",null).setPositiveButton("Встановити",(d,w)->install()).show();});
            }catch(Exception e){android.util.Log.e("NaochnoUpdate","Download failed",e);tmp.delete();activity.runOnUiThread(()->{busy=false;message("Не вдалося завантажити оновлення","Перевірте інтернет-з’єднання та спробуйте ще раз.");});}
            finally{if(conn!=null)conn.disconnect();}
        },"naochno-update-download").start();
    }
    /** Android 6 predates ISRG Root X1, which signs GitHub release downloads. */
    private javax.net.ssl.SSLSocketFactory legacyTls() throws Exception {
        javax.net.ssl.TrustManagerFactory system=javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());system.init((java.security.KeyStore)null);
        javax.net.ssl.X509TrustManager defaultTrust=(javax.net.ssl.X509TrustManager)system.getTrustManagers()[0];
        java.security.KeyStore extra=java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType());extra.load(null,null);
        try(InputStream cert=activity.getResources().openRawResource(R.raw.isrg_root_x1)){extra.setCertificateEntry("isrg-root-x1",java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(cert));}
        javax.net.ssl.TrustManagerFactory factory=javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());factory.init(extra);
        javax.net.ssl.X509TrustManager additional=(javax.net.ssl.X509TrustManager)factory.getTrustManagers()[0];
        javax.net.ssl.X509TrustManager combined=new javax.net.ssl.X509TrustManager(){
            @Override public void checkClientTrusted(java.security.cert.X509Certificate[] chain,String auth) throws java.security.cert.CertificateException {defaultTrust.checkClientTrusted(chain,auth);}
            @Override public void checkServerTrusted(java.security.cert.X509Certificate[] chain,String auth) throws java.security.cert.CertificateException {try{defaultTrust.checkServerTrusted(chain,auth);}catch(java.security.cert.CertificateException e){additional.checkServerTrusted(chain,auth);}}
            @Override public java.security.cert.X509Certificate[] getAcceptedIssuers(){return defaultTrust.getAcceptedIssuers();}
        };
        javax.net.ssl.SSLContext ssl=javax.net.ssl.SSLContext.getInstance("TLS");ssl.init(null,new javax.net.ssl.TrustManager[]{combined},null);return ssl.getSocketFactory();
    }
    private void install(){
        if(Build.VERSION.SDK_INT>=26&&!activity.getPackageManager().canRequestPackageInstalls()){
            awaitingSettings=true;
            new AlertDialog.Builder(activity).setTitle("Дозвіл на встановлення").setMessage("Дозвольте «Наочно» встановлювати оновлення, потім поверніться до застосунку.").setNegativeButton("Скасувати",(d,w)->awaitingSettings=false).setPositiveButton("Відкрити налаштування",(d,w)->activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())))).show();return;
        }
        Intent intent;
        if(Build.VERSION.SDK_INT<24){
            try{
                File directory=activity.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);if(directory==null)throw new Exception("storage");
                File target=new File(directory,"naochno-update.apk");
                try(InputStream input=new java.io.FileInputStream(new File(activity.getCacheDir(),"update.apk"));FileOutputStream output=new FileOutputStream(target)){byte[] buffer=new byte[16384];int n;while((n=input.read(buffer))!=-1)output.write(buffer,0,n);}
                intent=new Intent(Intent.ACTION_VIEW);intent.setDataAndType(Uri.fromFile(target),"application/vnd.android.package-archive");
            }catch(Exception e){message("Не вдалося відкрити інсталятор","Перевірте доступне місце та спробуйте ще раз.");return;}
        }else{
            Uri uri=Uri.parse("content://"+activity.getPackageName()+".updates/update.apk");
            intent=new Intent(Intent.ACTION_INSTALL_PACKAGE);intent.setDataAndType(uri,"application/vnd.android.package-archive");intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);intent.setClipData(android.content.ClipData.newRawUri("update",uri));
        }
        try{activity.startActivity(intent);}catch(Exception e){android.util.Log.e("NaochnoUpdate","Installer failed",e);message("Не вдалося відкрити інсталятор","Спробуйте ще раз перевірити оновлення.");}
    }
    void onResume(){if(awaitingSettings){awaitingSettings=false;if(Build.VERSION.SDK_INT>=26&&activity.getPackageManager().canRequestPackageInstalls()&&readyVersion!=null)install();}}
}
