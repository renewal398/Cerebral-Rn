package io.capawesome.capacitorjs.plugins.appupdate;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import com.getcapacitor.JSObject;
import com.getcapacitor.Logger;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.android.play.core.appupdate.AppUpdateInfo;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.appupdate.AppUpdateOptions;
import com.google.android.play.core.install.InstallState;
import com.google.android.play.core.install.InstallStateUpdatedListener;

/* JADX INFO: loaded from: classes.dex */
@CapacitorPlugin(name = AppUpdatePlugin.TAG)
public class AppUpdatePlugin extends Plugin {
    public static final String ERROR_GET_APP_INFO_FAILED = "Unable to get app info.";
    public static final String ERROR_GOOGLE_PLAY_SERVICES_UNAVAILABLE = "GooglePlayServices are not available.";
    public static final String TAG = "AppUpdate";
    public static final int UPDATE_CANCELED = 1;
    public static final int UPDATE_FAILED = 2;
    public static final int UPDATE_INFO_MISSING = 5;
    public static final int UPDATE_NOT_ALLOWED = 4;
    public static final int UPDATE_NOT_AVAILABLE = 3;
    public static final int UPDATE_OK = 0;
    private AppUpdateInfo appUpdateInfo;
    private AppUpdateManager appUpdateManager;
    private ActivityResultLauncher<IntentSenderRequest> flexibleUpdateLauncher;
    private ActivityResultLauncher<IntentSenderRequest> immediateUpdateLauncher;
    private InstallStateUpdatedListener listener;
    private PluginCall savedFlexibleUpdateCall;
    private PluginCall savedImmediateUpdateCall;

    @Override // com.getcapacitor.Plugin
    public void load() {
        this.appUpdateManager = AppUpdateManagerFactory.create(getContext());
        this.immediateUpdateLauncher = this.bridge.registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), new ActivityResultCallback() { // from class: io.capawesome.capacitorjs.plugins.appupdate.AppUpdatePlugin$$ExternalSyntheticLambda3
            @Override // androidx.activity.result.ActivityResultCallback
            public final void onActivityResult(Object obj) {
                this.f$0.lambda$load$0((ActivityResult) obj);
            }
        });
        this.flexibleUpdateLauncher = this.bridge.registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), new ActivityResultCallback() { // from class: io.capawesome.capacitorjs.plugins.appupdate.AppUpdatePlugin$$ExternalSyntheticLambda4
            @Override // androidx.activity.result.ActivityResultCallback
            public final void onActivityResult(Object obj) {
                this.f$0.lambda$load$1((ActivityResult) obj);
            }
        });
    }

    @PluginMethod
    public void getAppUpdateInfo(final PluginCall pluginCall) {
        try {
            if (!isGooglePlayServicesAvailable()) {
                pluginCall.reject(ERROR_GOOGLE_PLAY_SERVICES_UNAVAILABLE);
                return;
            }
            Task<AppUpdateInfo> appUpdateInfo = this.appUpdateManager.getAppUpdateInfo();
            appUpdateInfo.addOnSuccessListener(new OnSuccessListener() { // from class: io.capawesome.capacitorjs.plugins.appupdate.AppUpdatePlugin$$ExternalSyntheticLambda1
                @Override // com.google.android.gms.tasks.OnSuccessListener
                public final void onSuccess(Object obj) {
                    this.f$0.lambda$getAppUpdateInfo$2(pluginCall, (AppUpdateInfo) obj);
                }
            });
            appUpdateInfo.addOnFailureListener(new OnFailureListener() { // from class: io.capawesome.capacitorjs.plugins.appupdate.AppUpdatePlugin$$ExternalSyntheticLambda2
                @Override // com.google.android.gms.tasks.OnFailureListener
                public final void onFailure(Exception exc) {
                    pluginCall.reject(exc.getMessage());
                }
            });
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            pluginCall.reject(e.getMessage());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$getAppUpdateInfo$2(PluginCall pluginCall, AppUpdateInfo appUpdateInfo) {
        this.appUpdateInfo = appUpdateInfo;
        try {
            PackageInfo packageInfo = getPackageInfo();
            JSObject jSObject = new JSObject();
            jSObject.put("currentVersionName", packageInfo.versionName);
            jSObject.put("currentVersionCode", String.valueOf(packageInfo.versionCode));
            jSObject.put("availableVersionCode", String.valueOf(appUpdateInfo.availableVersionCode()));
            jSObject.put("updateAvailability", appUpdateInfo.updateAvailability());
            jSObject.put("updatePriority", appUpdateInfo.updatePriority());
            jSObject.put("immediateUpdateAllowed", appUpdateInfo.isUpdateTypeAllowed(1));
            jSObject.put("flexibleUpdateAllowed", appUpdateInfo.isUpdateTypeAllowed(0));
            Integer numClientVersionStalenessDays = appUpdateInfo.clientVersionStalenessDays();
            if (numClientVersionStalenessDays != null) {
                jSObject.put("clientVersionStalenessDays", (Object) numClientVersionStalenessDays);
            }
            jSObject.put("installStatus", appUpdateInfo.installStatus());
            pluginCall.resolve(jSObject);
        } catch (PackageManager.NameNotFoundException unused) {
            pluginCall.reject(ERROR_GET_APP_INFO_FAILED);
        }
    }

    @PluginMethod
    public void openAppStore(PluginCall pluginCall) {
        try {
            String string = pluginCall.getString("androidPackageName");
            if (string == null) {
                string = getContext().getPackageName();
            }
            try {
                getBridge().getActivity().startActivity(new Intent("android.intent.action.VIEW", Uri.parse("market://details?id=" + string)));
            } catch (ActivityNotFoundException unused) {
                getBridge().getActivity().startActivity(new Intent("android.intent.action.VIEW", Uri.parse("https://play.google.com/store/apps/details?id=" + string)));
            }
            pluginCall.resolve();
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            pluginCall.reject(e.getMessage());
        }
    }

    @PluginMethod
    public void performImmediateUpdate(PluginCall pluginCall) {
        try {
            if (readyForUpdate(pluginCall, 1)) {
                this.savedImmediateUpdateCall = pluginCall;
                this.appUpdateManager.startUpdateFlowForResult(this.appUpdateInfo, this.immediateUpdateLauncher, AppUpdateOptions.newBuilder(1).build());
            }
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            pluginCall.reject(e.getMessage());
        }
    }

    @PluginMethod
    public void startFlexibleUpdate(PluginCall pluginCall) {
        try {
            if (readyForUpdate(pluginCall, 0)) {
                this.savedFlexibleUpdateCall = pluginCall;
                InstallStateUpdatedListener installStateUpdatedListener = new InstallStateUpdatedListener() { // from class: io.capawesome.capacitorjs.plugins.appupdate.AppUpdatePlugin$$ExternalSyntheticLambda0
                    @Override // com.google.android.play.core.listener.StateUpdatedListener
                    public final void onStateUpdate(InstallState installState) {
                        this.f$0.lambda$startFlexibleUpdate$4(installState);
                    }
                };
                this.listener = installStateUpdatedListener;
                this.appUpdateManager.registerListener(installStateUpdatedListener);
                this.appUpdateManager.startUpdateFlowForResult(this.appUpdateInfo, this.flexibleUpdateLauncher, AppUpdateOptions.newBuilder(0).build());
            }
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            pluginCall.reject(e.getMessage());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$startFlexibleUpdate$4(InstallState installState) {
        int iInstallStatus = installState.installStatus();
        JSObject jSObject = new JSObject();
        jSObject.put("installStatus", iInstallStatus);
        if (iInstallStatus == 2) {
            jSObject.put("bytesDownloaded", installState.bytesDownloaded());
            jSObject.put("totalBytesToDownload", installState.totalBytesToDownload());
        }
        notifyListeners("onFlexibleUpdateStateChange", jSObject);
    }

    @PluginMethod
    public void completeFlexibleUpdate(PluginCall pluginCall) {
        try {
            unregisterListener();
            this.appUpdateManager.completeUpdate();
            pluginCall.resolve();
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            pluginCall.reject(e.getMessage());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: handleImmediateUpdateResult, reason: merged with bridge method [inline-methods] */
    public void lambda$load$0(ActivityResult activityResult) {
        try {
            this.appUpdateInfo = null;
            if (this.savedImmediateUpdateCall == null) {
                return;
            }
            JSObject jSObject = new JSObject();
            int resultCode = activityResult.getResultCode();
            if (resultCode == -1) {
                jSObject.put("code", 0);
            } else if (resultCode == 0) {
                jSObject.put("code", 1);
            } else if (resultCode == 1) {
                jSObject.put("code", 2);
            }
            this.savedImmediateUpdateCall.resolve(jSObject);
            this.savedImmediateUpdateCall = null;
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            PluginCall pluginCall = this.savedImmediateUpdateCall;
            if (pluginCall != null) {
                pluginCall.reject(e.getMessage());
                this.savedImmediateUpdateCall = null;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX INFO: renamed from: handleFlexibleUpdateResult, reason: merged with bridge method [inline-methods] */
    public void lambda$load$1(ActivityResult activityResult) {
        try {
            int resultCode = activityResult.getResultCode();
            if (resultCode != -1) {
                unregisterListener();
            }
            this.appUpdateInfo = null;
            if (this.savedFlexibleUpdateCall == null) {
                return;
            }
            JSObject jSObject = new JSObject();
            if (resultCode == -1) {
                jSObject.put("code", 0);
            } else if (resultCode == 0) {
                jSObject.put("code", 1);
            } else if (resultCode == 1) {
                jSObject.put("code", 2);
            }
            this.savedFlexibleUpdateCall.resolve(jSObject);
            this.savedFlexibleUpdateCall = null;
        } catch (Exception e) {
            Logger.error(TAG, e.getMessage(), e);
            PluginCall pluginCall = this.savedFlexibleUpdateCall;
            if (pluginCall != null) {
                pluginCall.reject(e.getMessage());
                this.savedFlexibleUpdateCall = null;
            }
        }
    }

    private boolean isGooglePlayServicesAvailable() {
        return GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this.bridge.getContext()) == 0;
    }

    private PackageInfo getPackageInfo() throws PackageManager.NameNotFoundException {
        String packageName = getContext().getPackageName();
        if (Build.VERSION.SDK_INT >= 33) {
            return getContext().getPackageManager().getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L));
        }
        return getContext().getPackageManager().getPackageInfo(packageName, 0);
    }

    private boolean readyForUpdate(PluginCall pluginCall, int i) {
        JSObject jSObject = new JSObject();
        AppUpdateInfo appUpdateInfo = this.appUpdateInfo;
        if (appUpdateInfo == null) {
            jSObject.put("code", 5);
            pluginCall.resolve(jSObject);
            return false;
        }
        if (appUpdateInfo.updateAvailability() != 2) {
            jSObject.put("code", 3);
            pluginCall.resolve(jSObject);
            return false;
        }
        if (this.appUpdateInfo.isUpdateTypeAllowed(i)) {
            return true;
        }
        jSObject.put("code", 4);
        pluginCall.resolve(jSObject);
        return false;
    }

    private void unregisterListener() {
        AppUpdateManager appUpdateManager;
        InstallStateUpdatedListener installStateUpdatedListener = this.listener;
        if (installStateUpdatedListener == null || (appUpdateManager = this.appUpdateManager) == null) {
            return;
        }
        appUpdateManager.unregisterListener(installStateUpdatedListener);
        this.listener = null;
    }
}
