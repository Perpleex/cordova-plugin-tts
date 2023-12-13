package com.wordsbaking.cordova.tts;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;

import org.apache.cordova.CordovaWebView;
import org.apache.cordova.CordovaInterface;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import android.os.Build;
import android.speech.tts.Voice;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeech.OnInitListener;
import android.speech.tts.UtteranceProgressListener;

import java.util.HashMap;
import java.util.Locale;
import java.util.*;

import org.apache.cordova.PluginResult;
import org.apache.cordova.PluginResult.Status;

import android.content.Intent;
import android.content.Context;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

/*
    Cordova Text-to-Speech Plugin
    https://github.com/vilic/cordova-plugin-tts

    by VILIC VANE
    https://github.com/vilic

    MIT License
*/

public class TTS extends CordovaPlugin implements OnInitListener {

    public static final String ERR_INVALID_OPTIONS = "ERR_INVALID_OPTIONS";
    public static final String ERR_NOT_INITIALIZED = "ERR_NOT_INITIALIZED";
    public static final String ERR_ERROR_INITIALIZING = "ERR_ERROR_INITIALIZING";
    public static final String ERR_UNKNOWN = "ERR_UNKNOWN";
    public static final String ERR_ABORTED = "ERR_ABORTED";
    public static final String ERR_ABORTED_INPLAY = "ERR_ABORTED_INPLAY";

    boolean ttsInitialized = false;
    TextToSpeech tts = null;
    Context context = null;

    @Override
    public void initialize(CordovaInterface cordova, final CordovaWebView webView) {
        context = cordova.getActivity().getApplicationContext();
        tts = new TextToSpeech(cordova.getActivity().getApplicationContext(), this);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override
            public void onStart(String s) {
                // do nothing
            }

            @Override
            public void onDone(String callbackId) {
                if (!callbackId.equals("")) {
                    CallbackContext context = new CallbackContext(callbackId, webView);
                    context.success();
                }
            }

            @Override
            public void onError(String callbackId) {
                if (!callbackId.equals("")) {
                    CallbackContext context = new CallbackContext(callbackId, webView);
                    context.error(ERR_UNKNOWN);
                }
            }

            
            @Override
            public void onStop(String callbackId, boolean inPlay) {
                if (!callbackId.equals("")) {
                    CallbackContext context = new CallbackContext(callbackId, webView);
                    if (inPlay){
                        context.error(ERR_ABORTED_INPLAY);
                    } else {
                        context.error(ERR_ABORTED);
                    }
                }
            }
        });
    }

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext)
            throws JSONException {
        if (action.equals("speak")) {
            speak(args, callbackContext);
        } else if (action.equals("stop")) {
            stop(args, callbackContext);
        } else if (action.equals("checkLanguage")) {
            checkLanguage(args, callbackContext);
        } else if (action.equals("getVoices")) {
            getVoices(args, callbackContext);
        } else if (action.equals("openInstallTts")) {
            callInstallTtsActivity(args, callbackContext);
        } else {
            return false;
        }
        return true;
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) {
            tts = null;
        } else {
            // warm up the tts engine with an empty string
            HashMap<String, String> ttsParams = new HashMap<String, String>();
            ttsParams.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "");
            tts.setLanguage(new Locale("en", "US"));
            tts.speak("", TextToSpeech.QUEUE_FLUSH, ttsParams);

            ttsInitialized = true;
        }
    }

    private void stop(JSONArray args, CallbackContext callbackContext)
            throws JSONException, NullPointerException {
        tts.stop();
    }

    private void callInstallTtsActivity(JSONArray args, CallbackContext callbackContext)
            throws JSONException, NullPointerException {

        PackageManager pm = context.getPackageManager();
        Intent installIntent = new Intent();
        installIntent.setAction(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA);
        ResolveInfo resolveInfo = pm.resolveActivity( installIntent, PackageManager.MATCH_DEFAULT_ONLY );

        if( resolveInfo == null ) {
            // Not able to find the activity which should be started for this intent
        } else {
            installIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(installIntent);
        }
    }


    private void checkLanguage(JSONArray args, CallbackContext callbackContext)
            throws JSONException, NullPointerException {
        Set<Locale> supportedLanguages = tts.getAvailableLanguages();
        String languages = "";
        if(supportedLanguages!= null) {
            for (Locale lang : supportedLanguages) {
                languages = languages + "," + lang;
            }
        }
        if (languages != "") {
            languages = languages.substring(1);
        }

        final PluginResult result = new PluginResult(PluginResult.Status.OK, languages);
        callbackContext.sendPluginResult(result);
    }

    private void getVoices(JSONArray args, CallbackContext callbackContext)
            throws JSONException, NullPointerException {
        String locale = args.getString(0);
        if (null == locale){
            locale="en-US";
        }
        String[] localeArgs = locale.split("-");
        String localeFormated = localeArgs[0] + "_" + localeArgs[1];
        Set<Voice> allSupportedVoices = tts.getVoices();
        JSONArray voicesArray = new JSONArray();
        if(allSupportedVoices!= null) {
            for (Voice voice : allSupportedVoices) {
                if(voice.getLocale().toString().equalsIgnoreCase(localeFormated) || voice.getName().contains(locale)){
                    JSONObject jsonObject= new JSONObject();
                    jsonObject.put("name",voice.getName());
                    jsonObject.put("locale",voice.getLocale().getCountry());
                    jsonObject.put("identifier",voice.hashCode());
                    jsonObject.put("quality",voice.getQuality()/100);
                    jsonObject.put("latency",voice.getLatency()/100);
                    jsonObject.put("localService",!voice.isNetworkConnectionRequired());                
                    voicesArray.put(jsonObject);
                }
            }
            if(voicesArray.length()==0){
                for (Voice voice : allSupportedVoices) {
                    JSONObject jsonObject= new JSONObject();
                    jsonObject.put("name",voice.getName());
                    jsonObject.put("locale",voice.getLocale().getCountry());
                    jsonObject.put("identifier",voice.hashCode());
                    jsonObject.put("quality",voice.getQuality()/100);
                    jsonObject.put("latency",voice.getLatency()/100);
                    jsonObject.put("localService",!voice.isNetworkConnectionRequired());
                    voicesArray.put(jsonObject);
                }
            }
        }
        final PluginResult result = new PluginResult(PluginResult.Status.OK, voicesArray);
        callbackContext.sendPluginResult(result);
    }

    private void speak(JSONArray args, CallbackContext callbackContext)
            throws JSONException, NullPointerException {
        JSONObject params = args.getJSONObject(0);

        if (params == null) {
            callbackContext.error(ERR_INVALID_OPTIONS);
            return;
        }

        String text;
        String locale;
        double rate;
        double volume;

        if (params.isNull("text")) {
            callbackContext.error(ERR_INVALID_OPTIONS);
            return;
        } else {
            text = params.getString("text");
        }

        if (params.isNull("locale")) {
            locale = "en-US";
        } else {
            locale = params.getString("locale");
        }

        if (params.isNull("rate")) {
            rate = 1.0;
        } else {
            rate = params.getDouble("rate");
        }

        if (params.isNull("volume")) {
            volume = 1.0;
        } else {
            volume = params.getDouble("volume");
        }

        if (tts == null) {
            callbackContext.error(ERR_ERROR_INITIALIZING);
            return;
        }

        if (!ttsInitialized) {
            callbackContext.error(ERR_NOT_INITIALIZED);
            return;
        }

        HashMap<String, String> ttsParams = new HashMap<String, String>();
        ttsParams.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, callbackContext.getCallbackId());
        ttsParams.put(TextToSpeech.Engine.KEY_PARAM_VOLUME, Double.toString(volume));
        String[] localeArgs = locale.split("-");
        tts.setLanguage(new Locale(localeArgs[0], localeArgs[1]));

        if(!params.isNull("identifier")){
            Set<Voice> allSupportedVoices = tts.getVoices();
            Voice selectedVoice = null;
            for (Voice voice : allSupportedVoices) {
                if (voice.hashCode() == params.getInt("identifier")){
                    selectedVoice=voice;
                }
            }

            if(!(null == selectedVoice)){
                tts.setVoice(selectedVoice);
            }
        }

        if (Build.VERSION.SDK_INT >= 26) {
            tts.setSpeechRate((float) rate * 0.7f);
        } else {
            tts.setSpeechRate((float) rate);
        }

        tts.speak(text, TextToSpeech.QUEUE_FLUSH, ttsParams);
    }
}
