package com.appsort.phone;

import android.content.Context;

enum Style {
    BLACK("Black",0xff141414,0xff080808,0xff292929,0xff202020,0xfffafafa,0xffbbbaba),
    WHITE("White",0xfffafafa,0xffe9e9e9,0xffffffff,0xfff5f5f5,0xff191919,0xff525252),
    CREAM("Cream",0xfff6efdf,0xffe9dac2,0xfffff9ec,0xfff6ebd6,0xff332a20,0xff695740),
    BURGUNDY("Burgundy",0xff351820,0xff190c10,0xff4d2731,0xff351622,0xffffedeb,0xffddaeb5);
    final String title;
    final int top, base, surface, shade, ink, muted;
    Style(String title,int top,int base,int surface,int shade,int ink,int muted) {
        this.title=title; this.top=top; this.base=base; this.surface=surface; this.shade=shade; this.ink=ink; this.muted=muted;
    }
    static Style read(Context c) { return values()[c.getSharedPreferences("studio",0).getInt("theme",0)]; }
}
