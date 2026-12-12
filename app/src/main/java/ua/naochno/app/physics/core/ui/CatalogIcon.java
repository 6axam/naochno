package ua.naochno.app.physics.core.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import ua.naochno.app.physics.core.ObjectSpec;

/** Small schematic illustration, with the object's own symbol as a fallback. */
final class CatalogIcon extends View {
  private final ObjectSpec spec;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  CatalogIcon(Context context, ObjectSpec spec) {
    super(context);
    this.spec = spec;
    setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  }
  @Override protected void onDraw(Canvas original) {
    super.onDraw(original);
    Canvas c = original;
    int save = c.save();
    c.scale(getWidth() / 48f, getHeight() / 48f);
    paint.setStyle(Paint.Style.FILL);
    paint.setColor(0xffe8f0fb);
    c.drawRoundRect(new RectF(1, 1, 47, 47), 10, 10, paint);
    paint.setColor(0xff5a7eb5);
    paint.setStrokeWidth(2);
    paint.setStrokeCap(Paint.Cap.ROUND);
    paint.setStrokeJoin(Paint.Join.ROUND);
    paint.setStyle(Paint.Style.STROKE);
    String[] parts = spec.typeId.split(":", 2);
    String group = parts.length == 2 ? parts[0] : "";
    String type = parts.length == 2 ? parts[1] : parts[0];
    if (type.equals("bulb") || type.equals("lamp")) {
      c.drawCircle(24, 20, 9, paint);
      c.drawLine(20, 28, 20, 33, paint); c.drawLine(28, 28, 28, 33, paint);
      c.drawLine(20, 33, 28, 33, paint); c.drawLine(21, 36, 27, 36, paint);
      c.drawLine(19, 17, 29, 24, paint); c.drawLine(29, 17, 19, 24, paint);
    } else if (type.equals("prism")) {
      Path p = new Path(); p.moveTo(24, 9); p.lineTo(38, 37); p.lineTo(10, 37); p.close(); c.drawPath(p, paint);
      paint.setColor(0xffdf9a52); c.drawLine(5, 23, 20, 23, paint);
      paint.setColor(0xff72aa80); c.drawLine(20, 23, 42, 30, paint);
    } else if (type.equals("converging") || type.equals("diverging")) {
      Path p = new Path(); p.moveTo(24, 7);
      if (type.equals("converging")) { p.cubicTo(12, 16, 12, 32, 24, 41); p.cubicTo(36, 32, 36, 16, 24, 7); }
      else { p.lineTo(15, 9); p.cubicTo(24, 18, 24, 30, 15, 39); p.lineTo(33, 39); p.cubicTo(24, 30, 24, 18, 33, 9); p.close(); }
      c.drawPath(p, paint); c.drawLine(5, 24, 43, 24, paint);
    } else if (type.equals("spring")) {
      Path p = new Path(); p.moveTo(24, 5); p.lineTo(24, 10);
      for (int i = 0; i < 6; i++) p.lineTo(i % 2 == 0 ? 16 : 32, 12 + i * 4);
      p.lineTo(24, 38); p.lineTo(24, 43); c.drawPath(p, paint);
    } else if (group.equals("optics") && type.equals("point")) {
      c.drawCircle(24,24,4,paint); for (int i=0;i<8;i++) { double a=i*Math.PI/4; c.drawLine(24+(float)Math.cos(a)*9,24+(float)Math.sin(a)*9,24+(float)Math.cos(a)*17,24+(float)Math.sin(a)*17,paint); }
    } else if (group.equals("optics") && type.equals("arrow")) {
      c.drawLine(24,39,24,9,paint); c.drawLine(24,9,17,17,paint); c.drawLine(24,9,31,17,paint);
    } else if (group.equals("mechanics") && type.equals("disc")) {
      c.drawCircle(24,24,14,paint); c.drawCircle(24,24,2,paint);
    } else if (group.equals("circuits") && (type.equals("source") || type.equals("capacitor"))) {
      c.drawLine(5, 24, 18, 24, paint); c.drawLine(30, 24, 43, 24, paint);
      c.drawLine(19, 13, 19, 35, paint); c.drawLine(29, type.equals("source") ? 18 : 13, 29, type.equals("source") ? 30 : 35, paint);
    } else if (group.equals("circuits") && (type.equals("resistor") || type.equals("rheostat"))) {
      c.drawLine(5, 24, 12, 24, paint); c.drawRect(12, 17, 36, 31, paint); c.drawLine(36, 24, 43, 24, paint);
      if (type.equals("rheostat")) c.drawLine(16, 36, 32, 12, paint);
    } else if (type.equals("mirror")) {
      c.drawLine(25, 8, 25, 40, paint); c.drawLine(30, 13, 34, 9, paint); c.drawLine(30, 22, 34, 18, paint); c.drawLine(30, 31, 34, 27, paint);
    } else if (type.equals("plate")) {
      c.drawRect(15, 8, 33, 40, paint); c.drawLine(5, 25, 15, 25, paint); c.drawLine(15, 25, 33, 19, paint); c.drawLine(33, 19, 43, 19, paint);
    } else if (type.equals("interface")) {
      paint.setStyle(Paint.Style.FILL); paint.setColor(0x555a9ed1); c.drawRect(24, 8, 39, 40, paint);
      paint.setColor(0xff5a7eb5); paint.setStyle(Paint.Style.STROKE); c.drawLine(24, 8, 24, 40, paint);
      c.drawLine(6, 13, 24, 25, paint); c.drawLine(24, 25, 42, 31, paint);
    } else if (type.equals("screen")) {
      c.drawLine(29, 7, 29, 41, paint); c.drawLine(5, 24, 29, 24, paint); c.drawCircle(29, 24, 3, paint);
    } else if (type.equals("beam")) {
      for (int y = 12; y <= 36; y += 6) { c.drawLine(6, y, 41, y, paint); c.drawLine(36, y-3, 41, y, paint); c.drawLine(36, y+3, 41, y, paint); }
    } else if (type.equals("laser") || type.equals("flashlight")) {
      if (type.equals("laser")) c.drawRoundRect(new RectF(6, 19, 25, 29), 3, 3, paint);
      else { Path p = new Path(); p.moveTo(6,19); p.lineTo(16,19); p.lineTo(25,13); p.lineTo(25,35); p.lineTo(16,29); p.lineTo(6,29); p.close(); c.drawPath(p,paint); }
      c.drawLine(25, 24, 42, 24, paint);
      if (type.equals("flashlight")) { c.drawLine(25, 20, 40, 14, paint); c.drawLine(25, 28, 40, 34, paint); }
      if (group.equals("circuits")) { c.drawCircle(8, 35, 2, paint); c.drawCircle(21, 35, 2, paint); c.drawLine(8, 31, 8, 33, paint); c.drawLine(21, 31, 21, 33, paint); }
    } else if (type.equals("magnet")) {
      c.drawRoundRect(new RectF(7, 16, 41, 32), 3, 3, paint); c.drawLine(24, 16, 24, 32, paint);
      paint.setStyle(Paint.Style.FILL); paint.setTextSize(10); paint.setTextAlign(Paint.Align.CENTER);
      c.drawText("N", 15, 27, paint); c.drawText("S", 33, 27, paint);
    } else if (type.equals("planet") || type.equals("star") || type.equals("satellite")) {
      c.drawCircle(24, 24, type.equals("star") ? 9 : 7, paint); c.drawOval(new RectF(5, 16, 43, 32), paint);
    } else if (type.equals("block") || type.equals("bar") || type.equals("weight")) {
      c.drawRect(12, 12, 36, 36, paint); c.drawLine(12, 12, 19, 7, paint); c.drawLine(19, 7, 41, 7, paint); c.drawLine(36, 12, 41, 7, paint); c.drawLine(41, 7, 41, 31, paint); c.drawLine(36, 36, 41, 31, paint);
    } else if (type.equals("floor") || type.equals("incline") || type.equals("wall")) {
      c.save(); if (type.equals("incline")) c.rotate(-25,24,24); else if (type.equals("wall")) c.rotate(90,24,24);
      c.drawLine(6, 22, 42, 22, paint); for (int x=11; x<42; x+=8) c.drawLine(x,22,x-5,30,paint); c.restore();
    } else if (type.equals("ruler")) {
      c.drawRoundRect(new RectF(7, 15, 41, 32), 2, 2, paint);
      for (int x = 12; x < 39; x += 5) c.drawLine(x, 15, x, x % 2 == 0 ? 22 : 20, paint);
    } else if (type.equals("positive") || type.equals("negative") || type.equals("test-charge")) {
      c.drawCircle(24, 24, 13, paint); c.drawLine(18, 24, 30, 24, paint);
      if (!type.equals("negative")) c.drawLine(24, 18, 24, 30, paint);
    } else if (type.equals("ammeter") || type.equals("voltmeter") || type.equals("galvanometer") || type.equals("manometer")) {
      c.drawCircle(24, 24, 14, paint); paint.setStyle(Paint.Style.FILL); paint.setTextAlign(Paint.Align.CENTER);
      paint.setTypeface(Typeface.DEFAULT_BOLD); paint.setTextSize(16); c.drawText(spec.symbol, 24, 30, paint);
    } else if (type.equals("compass")) {
      c.drawCircle(24, 24, 15, paint); Path p = new Path(); p.moveTo(29, 15); p.lineTo(26, 26); p.lineTo(17, 33); p.lineTo(21, 21); p.close(); c.drawPath(p, paint);
    } else if (type.equals("inductor") || type.equals("solenoid") || type.equals("pickup")) {
      c.drawLine(4, 24, 8, 24, paint);
      for (int x = 8; x < 36; x += 7) c.drawOval(new RectF(x, 15, x + 7, 33), paint);
      c.drawLine(36, 24, 44, 24, paint);
    } else if (type.equals("switch")) {
      c.drawLine(5, 27, 15, 27, paint); c.drawCircle(16, 27, 2, paint);
      c.drawLine(18, 26, 32, 16, paint); c.drawCircle(34, 27, 2, paint); c.drawLine(36, 27, 43, 27, paint);
    } else if (group.equals("fluids") && (type.equals("water") || type.equals("oil") || type.equals("glycerin"))) {
      c.drawLine(10, 9, 10, 38, paint); c.drawLine(10, 38, 38, 38, paint); c.drawLine(38, 38, 38, 9, paint);
      c.drawLine(11, 23, 37, 23, paint); paint.setColor(0x665a9acb); paint.setStyle(Paint.Style.FILL); c.drawRect(12, 24, 36, 36, paint);
    } else if (type.equals("thermometer")) {
      c.drawRoundRect(new RectF(20, 7, 28, 32), 4, 4, paint); c.drawCircle(24, 34, 6, paint); c.drawLine(24, 16, 24, 35, paint);
    } else if (type.equals("vessel") || type.equals("piston")) {
      c.drawRect(13, 10, 35, 38, paint); c.drawLine(14, 20, 34, 20, paint);
      if (type.equals("piston")) { c.drawLine(24, 8, 24, 20, paint); c.drawLine(17, 8, 31, 8, paint); }
    } else if (group.equals("waves") && type.equals("speaker")) {
      Path p=new Path(); p.moveTo(8,19); p.lineTo(15,19); p.lineTo(24,11); p.lineTo(24,37); p.lineTo(15,29); p.lineTo(8,29); p.close(); c.drawPath(p,paint); c.drawArc(new RectF(20,13,38,35),-55,110,false,paint); c.drawArc(new RectF(21,7,44,41),-55,110,false,paint);
    } else if (group.equals("waves") && type.equals("water-source")) {
      c.drawCircle(24,24,3,paint); c.drawCircle(24,24,9,paint); c.drawCircle(24,24,16,paint);
    } else if (group.equals("waves")) {
      Path p = new Path(); p.moveTo(5, 24); p.cubicTo(9, 11, 14, 11, 18, 24); p.cubicTo(22, 37, 27, 37, 31, 24); p.cubicTo(35, 11, 40, 11, 44, 24); c.drawPath(p, paint);
    } else if (type.equals("train")) {
      c.drawRoundRect(new RectF(7, 13, 41, 33), 5, 5, paint); c.drawLine(12, 20, 36, 20, paint); c.drawCircle(15, 36, 3, paint); c.drawCircle(33, 36, 3, paint);
    } else if (group.equals("atomic") || group.equals("nuclear")) {
      c.drawCircle(24, 24, 4, paint); c.drawOval(new RectF(6, 16, 42, 32), paint);
      c.save(); c.rotate(60, 24, 24); c.drawOval(new RectF(6, 16, 42, 32), paint); c.restore();
    } else {
      paint.setStyle(Paint.Style.FILL);
      paint.setColor(0xff456a9b);
      paint.setTextAlign(Paint.Align.CENTER);
      paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
      paint.setTextSize(spec.symbol.length() > 3 ? 14 : 22);
      c.drawText(spec.symbol, 24, 24 - (paint.ascent() + paint.descent()) / 2, paint);
    }
    c.restoreToCount(save);
  }
}
