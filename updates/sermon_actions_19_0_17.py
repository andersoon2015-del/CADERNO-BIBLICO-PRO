#!/usr/bin/env python3
"""Staged UI refinement; apply after product_polish_19_0_16.py."""
from pathlib import Path
import sys
root=Path(sys.argv[1]);pkg=root/'app/src/main/java/br/com/cadernobiblico/pro';res=root/'app/src/main/res/drawable'
def edit(path,changes):
    s=path.read_text(encoding='utf-8')
    for old,new in changes:
        if s.count(old)!=1:raise RuntimeError(f'{path.name}: expected one match: {old[:150]}')
        s=s.replace(old,new,1)
    path.write_text(s,encoding='utf-8')
# A small dedicated design system for sermon actions, independent of legacy tabs.
for name,geometry in {
 'sermon_book':'M12,5 Q7,2 3,4 V20 Q7,18 12,21 Q17,18 21,20 V4 Q17,2 12,5 Z M12,5 V21',
 'sermon_tools':'M4,6 H20 M4,12 H20 M4,18 H20 M9,3 V9 M15,9 V15 M10,15 V21',
 'sermon_arrange':'M9,5 H21 M9,12 H21 M9,19 H21 M3,4 H5 V7 M3,11 H5 L3,14 H5 M3,18 H5 V21 H3',
}.items():
    (res/(name+'.xml')).write_text(f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24"><path android:fillColor="#00000000" android:strokeColor="#203743" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{geometry}"/></vector>',encoding='utf-8')
p=pkg/'SermonWorkspace.java'
edit(p,[
 (' static void compact(MainActivity a){',''' static android.graphics.drawable.GradientDrawable surface(MainActivity a,int color,int stroke,int radius){
  android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(a.dp(radius));
  if(stroke!=0)d.setStroke(a.dp(1),stroke);return d;
 }
 static void styleAction(MainActivity a,Button b,int icon,boolean primary,boolean tab){
  boolean dark=a.privacy.getBoolean("dark",false);
  int fg=primary?0xffffffff:(dark?0xffe8edee:0xff203743);
  int fill=primary?(dark?0xff395661:0xff203743):(tab?(dark?0xff292d2f:0xffebece8):(dark?0xff24292b:0xffffffff));
  int stroke=primary||tab?0:(dark?0xff536064:0xffd6ddde);
  b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(primary?0x26ffffff:0x180e303f),surface(a,fill,stroke,14),null));
  b.setTextColor(fg);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
  b.setGravity(Gravity.CENTER);b.setPadding(a.dp(12),a.dp(8),a.dp(12),a.dp(8));
  b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(a.dp(48));b.setMinimumHeight(a.dp(48));
  b.setElevation(0);b.setStateListAnimator(null);b.setSingleLine(false);b.setMaxLines(2);
  b.setCompoundDrawablesRelative(null,null,null,null);
  if(icon!=0){android.graphics.drawable.Drawable d=a.getDrawable(icon).mutate();d.setTint(fg);d.setBounds(0,0,a.dp(20),a.dp(20));b.setCompoundDrawablesRelative(d,null,null,null);b.setCompoundDrawablePadding(a.dp(8));}
 }
 static void pair(MainActivity a,LinearLayout row,Button first,Button second,int firstIcon,int secondIcon,boolean primarySecond,boolean tabs){
  row.setBaselineAligned(false);
  row.setPadding(0,a.dp(8),0,a.dp(8));
  styleAction(a,first,firstIcon,false,tabs);styleAction(a,second,secondIcon,primarySecond,tabs);
  LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,a.dp(tabs?48:54),1);
  LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,a.dp(tabs?48:54),primarySecond&&!tabs?1.25f:1f);
  right.setMarginStart(a.dp(12));row.addView(first,left);row.addView(second,right);
 }
 static void footer(MainActivity a,LinearLayout row){
  row.setPadding(0,a.dp(14),0,a.dp(10));
  row.setBackgroundColor(a.privacy.getBoolean("dark",false)?0xff181a1b:0xfff7f7f3);
 }
 static void compact(MainActivity a){'''),
 ('tabs.addView(original,new LinearLayout.LayoutParams(0,a.dp(44),1));tabs.addView(outline,new LinearLayout.LayoutParams(0,a.dp(44),1));host.addView(tabs);','pair(a,tabs,original,outline,0,0,false,true);host.addView(tabs);'),
 ('a.modern.styleTab(original,true);a.modern.styleTab(outline,false);','styleAction(a,original,0,true,true);styleAction(a,outline,0,false,true);'),
 ('a.modern.styleTab(original,false);a.modern.styleTab(outline,true);','styleAction(a,original,0,false,true);styleAction(a,outline,0,true,true);'),
 ('action.addView(arrange,new LinearLayout.LayoutParams(0,a.dp(48),1));action.addView(more,new LinearLayout.LayoutParams(0,a.dp(48),1));host.addView(action,2);','pair(a,action,arrange,more,R.drawable.sermon_arrange,R.drawable.sermon_tools,false,false);host.addView(action,2);'),
 ('bottom.addView(save,new LinearLayout.LayoutParams(0,a.dp(48),1));bottom.addView(preach,new LinearLayout.LayoutParams(0,a.dp(48),1));a.root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));','pair(a,bottom,save,preach,R.drawable.product_save,R.drawable.sermon_book,true,false);footer(a,bottom);a.root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));'),
 ('bottom.addView(edit,new LinearLayout.LayoutParams(0,a.dp(48),1));bottom.addView(preach,new LinearLayout.LayoutParams(0,a.dp(48),1));a.root.addView(bottom);','pair(a,bottom,edit,preach,R.drawable.product_pen,R.drawable.sermon_book,true,false);footer(a,bottom);a.root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));')
])
# Remove the automatic devotional tool from navigation, without deleting
# personal journal entries, imported books, or the daily Bible verse.
edit(pkg/'HomeShelf.java',[
 ('  ui.tile(second,"home-devotional","plan","Devocional","",false,a.ten::daily);\n',''),
 ('  ui.tile(second,"home-reading-plan","plan","Plano de leitura","",false,a::readingPlan);','  ui.tile(second,"home-reading-plan","plan","Plano de leitura","",false,a::readingPlan);\n  ui.tile(second,"home-search","contextSearch","Pesquisar","",false,a::contextualSearch);'),
 ('  ui.tile(third,"home-search","contextSearch","Pesquisar","",false,a::contextualSearch);\n','')
])
edit(pkg/'MoreUi.java',[('  item(g,"plan-devotional","journal","Devocional","Reflexão para o dia",a.ten::daily);\n','')])
# Some legacy shortcuts were already removed by earlier revisions.
for filename,shortcut in [
 ('MainActivity.java','addButton("Devocional de hoje",()->ten.daily());'),
 ('StudyTen.java','a.addButton("Devocional de hoje",this::daily);'),
 ('StudyPlus.java','a.addButton("Devocionais guiados",this::devotional);')
]:
    target=pkg/filename
    code=target.read_text(encoding='utf-8')
    target.write_text(code.replace(shortcut,''),encoding='utf-8')
# The legacy StudyNine menu is already replaced by MoreUi; no old label remains there.
edit(pkg/'LibrarySafety.java',[('Caderno Bíblico Pro 19.0.16','Caderno Bíblico Pro 19.0.17')])
edit(root/'app/build.gradle',[("versionCode 61; versionName '19.0.16'","versionCode 62; versionName '19.0.17'")])
edit(root/'tests/seventeen_candidate.py',[("c.version(build)=='19.0.16'","c.version(build)=='19.0.17'")])
p=root/'app/src/androidTest/java/br/com/cadernobiblico/pro/LibrarySmoke.java'
edit(p,[
 ('"Home has clear study and preparation shortcuts");','''"Home has clear study and preparation shortcuts");
   check(ui(()->a.root.findViewWithTag("home-devotional")==null&&a.root.findViewWithTag("daily-verse-card")!=null),"Devotional removed from home while daily verse remains");'''),
 ('"Saved sermon opens in read-only preview");','''"Saved sermon opens in read-only preview");
   check(ui(()->{
     android.widget.Button edit=(android.widget.Button)a.root.findViewWithTag("sermon-preview-edit");
     android.widget.Button preach=(android.widget.Button)a.root.findViewWithTag("sermon-preview-pulpit");
     android.widget.LinearLayout.LayoutParams lp=(android.widget.LinearLayout.LayoutParams)preach.getLayoutParams();
     return lp.getMarginStart()>=a.dp(12)&&lp.height>=a.dp(54)&&edit.getCompoundDrawablesRelative()[0]!=null&&preach.getCompoundDrawablesRelative()[0]!=null;
   }),"Preview actions have independent rounded styles, icons and spacing");'''),
 ('"Editor keeps essential controls and separates original and outline");','''"Editor keeps essential controls and separates original and outline");
   check(ui(()->{
     android.widget.Button organize=(android.widget.Button)a.root.findViewWithTag("sermon-organize");
     android.widget.Button tools=(android.widget.Button)a.root.findViewWithTag("sermon-tools");
     return organize.getCompoundDrawablesRelative()[0]!=null&&tools.getCompoundDrawablesRelative()[0]!=null&&((android.widget.LinearLayout.LayoutParams)tools.getLayoutParams()).getMarginStart()>=a.dp(12);
   }),"Editor toolbar uses spaced independent actions");''')
])
print('19.0.17: ações de pregação refinadas, sem devocional automático; versículo diário preservado.')
