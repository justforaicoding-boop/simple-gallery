package com.mendl.simplegallery;

import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

public class FullImageActivity extends AppCompatActivity {

    public static final String EXTRA_URI = "extra_uri";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_full_image);

        ImageView imageView = findViewById(R.id.fullImageView);
        ImageButton btnClose = findViewById(R.id.btnClose);

        String uriString = getIntent().getStringExtra(EXTRA_URI);
        if (uriString != null) {
            imageView.setImageURI(Uri.parse(uriString));
        }

        btnClose.setOnClickListener(v -> finish());
        imageView.setOnClickListener(v -> finish());
    }
}
