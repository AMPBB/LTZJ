package com.example.ltzj;

import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class GameSurface extends AppCompatActivity {

    private boolean component_init_is_done=false;
    private GameSurfaceRender gsfv;
    private GLSurfaceView glsfv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        component_init();
        if(component_init_is_done) {
            setContentView(glsfv);
        } else {
            Toast.makeText(this,"opengl es 3.* init failed",Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void component_init() {
        try {
            glsfv = new GLSurfaceView(this);
            glsfv.setEGLContextClientVersion(3);
            gsfv = new GameSurfaceRender(this);
            glsfv.setRenderer(gsfv);
            glsfv.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
//            glsfv.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
            component_init_is_done = true;
        } catch(Exception e) {
            e.printStackTrace();
            component_init_is_done = false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (glsfv != null) {
            glsfv.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (glsfv != null) {
            glsfv.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        glsfv = null;
        gsfv = null;
    }
}