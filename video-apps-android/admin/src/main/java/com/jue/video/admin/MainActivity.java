package com.jue.video.admin;
import android.app.Activity;import android.content.Intent;import android.net.Uri;import android.os.Bundle;import android.webkit.*;
public class MainActivity extends Activity { private WebView web; private ValueCallback<Uri[]> cb;
 @Override protected void onCreate(Bundle s){super.onCreate(s);web=new WebView(this);
  WebSettings ws=web.getSettings();ws.setJavaScriptEnabled(true);ws.setDomStorageEnabled(true);ws.setMediaPlaybackRequiresUserGesture(false);
  web.setWebViewClient(new WebViewClient());
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> callback,FileChooserParams params){
    if(cb!=null)cb.onReceiveValue(null);cb=callback;
    Intent i=params.createIntent();try{startActivityForResult(i,1001);return true;}catch(Exception e){cb=null;return false;}}});
  setContentView(web);web.loadUrl("https://min8244m-cloud.github.io/myancash-pro/video-app/admin/");}
 @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);
  if(req==1001&&cb!=null){Uri[] r=null;if(res==RESULT_OK&&data!=null&&data.getData()!=null)r=new Uri[]{data.getData()};cb.onReceiveValue(r);cb=null;}}
 @Override public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else super.onBackPressed();}}
