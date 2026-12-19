package com.benny.openlauncher.util;

import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.BitmapDrawable;

import com.benny.openlauncher.model.App;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xmlpull.v1.XmlPullParser;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class IconPackHelper {
    private static final Logger LOG = LoggerFactory.getLogger("IconPackHelper");

    /** Parsed appfilter.xml: component -> drawable, plus iconback/mask/upon/scale values. */
    private static class AppFilter {
        final Map<String, String> componentToDrawable = new HashMap<>();
        final Map<String, String> extras = new HashMap<>();
    }

    public static void applyIconPack(AppManager appManager, final int iconSize, String iconPackName, List<App> apps) {
        Resources iconPackResources = null;
        int intResourceBack = 0;
        int intResourceMask = 0;
        int intResourceUpon = 0;
        float scale = 1;

        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setAntiAlias(true);

        Paint origP = new Paint(Paint.FILTER_BITMAP_FLAG);
        origP.setAntiAlias(true);

        Paint maskP = new Paint(Paint.FILTER_BITMAP_FLAG);
        maskP.setAntiAlias(true);
        maskP.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));

        AppFilter appFilter = null;
        if (!iconPackName.equals("")) {
            try {
                iconPackResources = appManager.getPackageManager().getResourcesForApplication(iconPackName);
            } catch (Exception e) {
                LOG.warn("Could not load icon pack resources", e);
            }
            if (iconPackResources != null) {
                // single pass over appfilter.xml for everything
                appFilter = parseAppFilter(iconPackResources, iconPackName);
                String backName = appFilter.extras.get("iconback");
                if (backName != null)
                    intResourceBack = iconPackResources.getIdentifier(backName, "drawable", iconPackName);
                String maskName = appFilter.extras.get("iconmask");
                if (maskName != null)
                    intResourceMask = iconPackResources.getIdentifier(maskName, "drawable", iconPackName);
                String uponName = appFilter.extras.get("iconupon");
                if (uponName != null)
                    intResourceUpon = iconPackResources.getIdentifier(uponName, "drawable", iconPackName);
                String scaleValue = appFilter.extras.get("scale");
                if (scaleValue != null) {
                    try {
                        scale = Float.parseFloat(scaleValue);
                    } catch (NumberFormatException e) {
                        LOG.warn("Bad icon pack scale: {}", scaleValue);
                    }
                }
            }
        }

        BitmapFactory.Options uniformOptions = new BitmapFactory.Options();
        uniformOptions.inPreferredConfig = Bitmap.Config.ARGB_8888;
        uniformOptions.inScaled = false;
        uniformOptions.inDither = false;

        Bitmap back = null;
        Bitmap mask = null;
        Bitmap upon = null;

        if (iconPackName.compareTo("") != 0 && iconPackResources != null) {
            try {
                if (intResourceBack != 0)
                    back = BitmapFactory.decodeResource(iconPackResources, intResourceBack, uniformOptions);
                if (intResourceMask != 0)
                    mask = BitmapFactory.decodeResource(iconPackResources, intResourceMask, uniformOptions);
                if (intResourceUpon != 0)
                    upon = BitmapFactory.decodeResource(iconPackResources, intResourceUpon, uniformOptions);
            } catch (Exception e) {
                LOG.warn("Could not decode icon pack back/mask/upon", e);
            }
        }

        try {
            for (int i = 0; i < apps.size(); i++) {
                if (iconPackResources == null || appFilter == null) {
                    continue;
                }
                String iconResource = appFilter.componentToDrawable.get(apps.get(i).getComponentName());
                int intResourceIcon = iconResource != null
                        ? iconPackResources.getIdentifier(iconResource, "drawable", iconPackName)
                        : 0;

                if (intResourceIcon != 0) {
                    // has single drawable for app
                    apps.get(i).setIcon(new BitmapDrawable(appManager.getContext().getResources(),
                            BitmapFactory.decodeResource(iconPackResources, intResourceIcon, uniformOptions)));
                } else {
                    Bitmap orig;
                    try {
                        orig = Bitmap.createBitmap(apps.get(i).getIcon().getIntrinsicWidth(), apps.get(i).getIcon().getIntrinsicHeight(), Bitmap.Config.ARGB_8888);
                    } catch (Exception e) {
                        continue;
                    }
                    apps.get(i).getIcon().setBounds(0, 0, apps.get(i).getIcon().getIntrinsicWidth(), apps.get(i).getIcon().getIntrinsicHeight());
                    apps.get(i).getIcon().draw(new Canvas(orig));

                    Bitmap scaledOrig = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888);
                    Bitmap scaledBitmap = Bitmap.createBitmap(iconSize, iconSize, Bitmap.Config.ARGB_8888);
                    Canvas canvas = new Canvas(scaledBitmap);

                    if (back != null)
                        canvas.drawBitmap(back, getResizedMatrix(back, iconSize, iconSize), p);

                    Canvas canvasOrig = new Canvas(scaledOrig);
                    Bitmap resizedOrig = getResizedBitmap(orig, (int) (iconSize * scale), (int) (iconSize * scale));
                    canvasOrig.drawBitmap(resizedOrig, scaledOrig.getWidth() - (resizedOrig.getWidth() / 2) - scaledOrig.getWidth() / 2, scaledOrig.getWidth() - (resizedOrig.getWidth() / 2) - scaledOrig.getWidth() / 2, origP);
                    if (resizedOrig != orig) resizedOrig.recycle();
                    orig.recycle();

                    if (mask != null)
                        canvasOrig.drawBitmap(mask, getResizedMatrix(mask, iconSize, iconSize), maskP);

                    Bitmap resizedScaled = getResizedBitmap(scaledOrig, iconSize, iconSize);
                    canvas.drawBitmap(resizedScaled, 0, 0, p);
                    if (resizedScaled != scaledOrig) resizedScaled.recycle();
                    scaledOrig.recycle();

                    if (upon != null)
                        canvas.drawBitmap(upon, getResizedMatrix(upon, iconSize, iconSize), p);

                    // scaledBitmap becomes the app icon; do not recycle it
                    apps.get(i).setIcon(new BitmapDrawable(appManager.getContext().getResources(), scaledBitmap));
                }
            }
        } finally {
            if (back != null) back.recycle();
            if (mask != null) mask.recycle();
            if (upon != null) upon.recycle();
        }
    }

    /** One pass over appfilter.xml, reading attributes by name. */
    private static AppFilter parseAppFilter(Resources resources, String packageName) {
        AppFilter filter = new AppFilter();
        XmlResourceParser xrp = null;
        try {
            int resourceValue = resources.getIdentifier("appfilter", "xml", packageName);
            if (resourceValue == 0) {
                return filter;
            }
            xrp = resources.getXml(resourceValue);
            int event = xrp.getEventType();
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    String tag = xrp.getName();
                    if ("item".equals(tag)) {
                        String component = xrp.getAttributeValue(null, "component");
                        String drawable = xrp.getAttributeValue(null, "drawable");
                        if (component != null && drawable != null) {
                            filter.componentToDrawable.put(component, drawable);
                        }
                    } else if ("iconback".equals(tag) || "iconmask".equals(tag) || "iconupon".equals(tag)) {
                        String value = xrp.getAttributeValue(null, "img1");
                        if (value == null && xrp.getAttributeCount() > 0) {
                            value = xrp.getAttributeValue(0);
                        }
                        if (value != null) {
                            filter.extras.put(tag, value);
                        }
                    } else if ("scale".equals(tag)) {
                        String value = xrp.getAttributeValue(null, "factor");
                        if (value == null && xrp.getAttributeCount() > 0) {
                            value = xrp.getAttributeValue(0);
                        }
                        if (value != null) {
                            filter.extras.put(tag, value);
                        }
                    }
                }
                event = xrp.next();
            }
        } catch (Exception e) {
            LOG.warn("Could not parse appfilter.xml", e);
        } finally {
            if (xrp != null) {
                xrp.close();
            }
        }
        return filter;
    }

    private static Bitmap getResizedBitmap(Bitmap bm, int newHeight, int newWidth) {
        int width = bm.getWidth();
        int height = bm.getHeight();
        float scaleWidth = ((float) newWidth) / width;
        float scaleHeight = ((float) newHeight) / height;
        Matrix matrix = new Matrix();
        matrix.postScale(scaleWidth, scaleHeight);
        return Bitmap.createBitmap(bm, 0, 0, width, height, matrix, true);
    }

    private static Matrix getResizedMatrix(Bitmap bm, int newHeight, int newWidth) {
        int width = bm.getWidth();
        int height = bm.getHeight();
        float scaleWidth = ((float) newWidth) / width;
        float scaleHeight = ((float) newHeight) / height;
        Matrix matrix = new Matrix();
        matrix.postScale(scaleWidth, scaleHeight);
        return matrix;
    }
}
