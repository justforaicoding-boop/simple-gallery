package com.mendl.simplegallery;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.appcompat.app.AppCompatActivity;

public class FullImageActivity extends AppCompatActivity {

    public static final String EXTRA_URI = "extra_uri";
    private Uri photoUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_full_image);

        ImageView imageView = findViewById(R.id.fullImageView);
        ImageButton btnClose = findViewById(R.id.btnClose);
        Button btnEdit = findViewById(R.id.btnEdit);
        Button btnShare = findViewById(R.id.btnShare);

        String uriString = getIntent().getStringExtra(EXTRA_URI);
        if (uriString != null) {
            photoUri = Uri.parse(uriString);
            imageView.setImageURI(photoUri);
        }

        btnClose.setOnClickListener(v -> finish());
        imageView.setOnClickListener(v -> finish());

        btnEdit.setOnClickListener(v -> {
            if (photoUri != null) {
                Intent intent = new Intent(this, EditPhotoActivity.class);
                intent.putExtra(EXTRA_URI, photoUri.toString());
                startActivity(intent);
            }
        });

        btnShare.setOnClickListener(v -> {
            if (photoUri != null) {
                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("image/*");
                shareIntent.putExtra(Intent.EXTRA_STREAM, photoUri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(shareIntent, "Share photo"));
            }
        });
    }
}
