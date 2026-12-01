package com.taile.knot;

import android.app.Application;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

public class KnotApplication extends Application {
    @Override public void onCreate(){
        super.onCreate();
        // Public Firebase identifiers; sender credentials only exist on the server.
        FirebaseApp.initializeApp(this,new FirebaseOptions.Builder()
            .setApplicationId("1:286919618707:android:1e9a6607d00c33c9ef9d66")
            .setApiKey("AIzaSyBIluW6YxAIYaa_rVZnixBj-OwRqBwHOeU")
            .setProjectId("authfbase-774b1").setGcmSenderId("286919618707").build());
        PushNotifications.channels(this);
    }
}
