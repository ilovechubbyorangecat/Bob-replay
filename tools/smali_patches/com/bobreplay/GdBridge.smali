.class public Lcom/bobreplay/GdBridge;
.super Ljava/lang/Object;
.source "GdBridge.java"

/**
 * Minimal bridge injected into a repackaged vanilla Geometry Dash APK.
 * Started from GD's main activity onResume (see tools/inject_gd.py). It simply
 * launches Bob Replay's OverlayService explicitly, so the replay UI appears on
 * top of GD. Requires Bob Replay to be installed on the device.
 */

.method public static startOverlay(Landroid/content/Context;)V
    .registers 3

    // Intent i = new Intent(context, com.bobreplay.OverlayService.class);
    const-class v1, Lcom/bobreplay/OverlayService;

    new-instance v2, Landroid/content/Intent;

    invoke-direct {v2, p0, v1}, Landroid/content/Intent;-><init>(Landroid/content/Context;Ljava/lang/Class;)V

    // context.startService(i);
    invoke-virtual {p0, v2}, Landroid/content/Context;->startService(Landroid/content/Intent;)Landroid/content/ComponentName;

    return-void
.end method
