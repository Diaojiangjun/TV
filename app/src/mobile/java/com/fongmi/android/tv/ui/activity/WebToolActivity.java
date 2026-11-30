package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.databinding.ActivityWebToolBinding;
import com.fongmi.android.tv.server.Server;
import com.fongmi.android.tv.ui.base.BaseActivity;

/**
 * Hosts the built-in web tools in a WebView instead of handing them to an
 * external browser. Keeping the page inside the app keeps the app in front,
 * so the local server is never left alone in the background where aggressive
 * vendor power management freezes it.
 */
public class WebToolActivity extends BaseActivity {

    private ActivityWebToolBinding mBinding;
    private ValueCallback<Uri[]> fileCallback;

    private final ActivityResultLauncher<Intent> fileLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> onFileChosen(result.getResultCode(), result.getData()));

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, WebToolActivity.class));
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityWebToolBinding.inflate(getLayoutInflater());
    }

    @Override
    protected boolean customWall() {
        return false;
    }

    @Override
    public void setSupportActionBar(@Nullable Toolbar toolbar) {
        super.setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        setSupportActionBar(mBinding.toolbar);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WebSettings settings = mBinding.webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        mBinding.webView.setWebViewClient(new WebViewClient());
        mBinding.webView.setWebChromeClient(new Chrome());
        Server.get().start();
        mBinding.webView.loadUrl(Server.get().getAddress(true));
    }

    @Override
    protected void onBackInvoked() {
        if (mBinding.webView.canGoBack()) mBinding.webView.goBack();
        else super.onBackInvoked();
    }

    @Override
    protected void onDestroy() {
        mBinding.webView.destroy();
        super.onDestroy();
    }

    private void onFileChosen(int resultCode, @Nullable Intent data) {
        if (fileCallback == null) return;
        fileCallback.onReceiveValue(resultCode == Activity.RESULT_OK ? WebChromeClient.FileChooserParams.parseResult(resultCode, data) : null);
        fileCallback = null;
    }

    private class Chrome extends WebChromeClient {

        @Override
        public void onProgressChanged(WebView view, int progress) {
            mBinding.progress.setVisibility(progress < 100 ? View.VISIBLE : View.GONE);
            mBinding.progress.setProgressCompat(progress, true);
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            fileCallback = callback;
            try {
                fileLauncher.launch(params.createIntent());
                return true;
            } catch (Exception e) {
                fileCallback = null;
                return false;
            }
        }
    }
}
