package com.kakao.talk.theme.marshadow;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import com.kakao.talk.theme.marshadow.databinding.MainActivityBinding;

/** 테마 앱을 열면 스플래시 이미지와 "테마 적용하기" 버튼을 보여 줍니다. */
public class MainActivity extends Activity {

    private static final String KAKAOTALK_SETTINGS_THEME_URI = "kakaotalk://settings/theme/";
    private static final String MARKET_URI = "market://details?id=";
    private static final String KAKAOTALK_PACKAGE_NAME = "com.kakao.talk";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MainActivityBinding binding = MainActivityBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setStatusBarColor(getResources().getColor(R.color.statusBarColor, null));

        binding.apply.setOnClickListener(v -> {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse(KAKAOTALK_SETTINGS_THEME_URI + getPackageName())));
            finish();
        });
        binding.market.setOnClickListener(v -> {
            startActivity(new Intent(Intent.ACTION_VIEW,
                    Uri.parse(MARKET_URI + KAKAOTALK_PACKAGE_NAME)));
            finish();
        });

        boolean installed = isKakaoTalkInstalled();
        binding.apply.setVisibility(installed ? View.VISIBLE : View.GONE);
        binding.market.setVisibility(installed ? View.GONE : View.VISIBLE);
    }

    private boolean isKakaoTalkInstalled() {
        try {
            getPackageManager().getPackageInfo(KAKAOTALK_PACKAGE_NAME, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }
}
