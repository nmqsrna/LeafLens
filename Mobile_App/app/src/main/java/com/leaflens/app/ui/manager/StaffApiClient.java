//date: 09_12_2026
//talks to the flask server for staff accounts (create, edit, reset password, delete)
//every call sends the supervisor's firebase id token so the server can check the role

package com.leaflens.app.ui.manager;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.leaflens.app.detection.ServerConfig;

import org.json.JSONObject;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class StaffApiClient {

    //error codes from the server, plus two from the app itself
    public static final String ERR_NO_CONNECTION = "no_connection";   //server off or wrong wifi
    public static final String ERR_NO_TOKEN = "no_token";             //not logged in

    //result comes back on the main thread (safe to update the screen)
    public interface Callback {
        void onSuccess(JSONObject body);
        void onError(String code);
    }

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    //long timeouts: the free online server sleeps when not used and takes about 1 minute to wake up
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private final Handler mainThread = new Handler(Looper.getMainLooper());

    //--------wake up the server--------

    //the free server sleeps after 15 minutes with no use
    //called when the staff tab opens, so it is awake by the time the manager saves
    public void wakeUp(){
        Request request = new Request.Builder()
                .url(ServerConfig.BASE_URL + "/health")
                .build();
        client.newCall(request).enqueue(new okhttp3.Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e){ }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response){
                response.close();
            }
        });
    }
    //--------staff actions--------

    //FR-STF-01: create staff with temp password
    public void createStaff(String name, String phone, String password, Callback cb){
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("phoneNumber", phone);
        body.put("password", password);
        send("POST", "/staff", new JSONObject(body), cb);
    }

    //FR-STF-04: edit name / phone
    public void updateStaff(String uid, String name, String phone, Callback cb){
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("phoneNumber", phone);
        send("PUT", "/staff/" + uid, new JSONObject(body), cb);
    }

    //FR-STF-04: new temp password
    public void resetPassword(String uid, String password, Callback cb){
        Map<String, Object> body = new HashMap<>();
        body.put("password", password);
        send("POST", "/staff/" + uid + "/reset-password", new JSONObject(body), cb);
    }

    //FR-STF-05: delete staff
    public void deleteStaff(String uid, Callback cb){
        send("DELETE", "/staff/" + uid, null, cb);
    }

    //--------send request--------

    private void send(String method, String path, @Nullable JSONObject json, Callback cb){
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if(user == null){
            cb.onError(ERR_NO_TOKEN);
            return;
        }

        //1. get a fresh id token (proves who is calling)
        user.getIdToken(false)
                .addOnSuccessListener(result -> {
                    RequestBody body = (json == null) ? null
                            : RequestBody.create(json.toString(), JSON);

                    Request request = new Request.Builder()
                            .url(ServerConfig.BASE_URL + path)
                            .header("Authorization", "Bearer " + result.getToken())
                            .method(method, body)
                            .build();

                    //2. send in background, answer back on main thread
                    client.newCall(request).enqueue(new okhttp3.Callback() {
                        @Override
                        public void onFailure(@NonNull Call call, @NonNull IOException e){
                            mainThread.post(() -> cb.onError(ERR_NO_CONNECTION));
                        }

                        @Override
                        public void onResponse(@NonNull Call call, @NonNull Response response){
                            JSONObject reply = readJson(response);
                            boolean ok = response.isSuccessful();
                            mainThread.post(() -> {
                                if(ok) cb.onSuccess(reply);
                                else cb.onError(reply.optString("code", "server_error"));
                            });
                        }
                    });
                })
                .addOnFailureListener(e -> cb.onError(ERR_NO_TOKEN));
    }

    //server reply text > json (empty json if unreadable)
    private JSONObject readJson(Response response){
        try(ResponseBody body = response.body()){
            if(body == null) return new JSONObject();
            return new JSONObject(body.string());
        }catch(Exception e){
            return new JSONObject();
        }
    }
}