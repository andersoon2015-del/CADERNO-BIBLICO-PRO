package br.com.cadernobiblico.pro;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Compact native settings. The existing device security implementation remains authoritative. */
final class SettingsUi {
 final MainActivity a;
 final boolean dark;
 final int ink,muted,paper,card,line,accent;
 SettingsUi(MainActivity a){this.a=a;dark=a.privacy.getBoolean("dark",false);ink=dark?0xffedf1f1:0xff243137;muted=dark?0xffb2bfc1:0xff657277;paper=dark?0xff181a1b:0xfff7f7f3;card=dark?0xff24292b:0xffffffff;line=dark?0xff414b4e:0xffdfe4e5;accent=dark?0xff8bb7bf:0xff203743;}
 int dp(int n){return a.dp(n);}
 GradientDrawable bg(int fill,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
 TextView text(String s,int size,int color,boolean bold){TextView t=a.text(s,size,color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
 LinearLayout column(){LinearLayout l=new LinearLayout(a);l.setOrientation(1);return l;}
 LinearLayout group(LinearLayout host,String title){
  TextView label=text(title,13,muted,true);label.setPadding(dp(4),dp(18),0,dp(8));host.addView(label);
  LinearLayout box=column();box.setBackground(bg(card,line,16));box.setPadding(dp(12),dp(4),dp(12),dp(4));host.addView(box,new LinearLayout.LayoutParams(-1,-2));return box;
 }
 LinearLayout row(LinearLayout group,String title,String desc){
  if(group.getChildCount()>0){View divider=new View(a);divider.setBackgroundColor(line);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.setMarginStart(dp(2));p.setMarginEnd(dp(2));group.addView(divider,p);}
  LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(60));r.setPadding(0,dp(8),0,dp(8));
  LinearLayout words=column();words.addView(text(title,16,ink,true));if(!desc.isEmpty()){TextView secondary=text(desc,12,muted,false);secondary.setPadding(0,dp(3),dp(8),0);words.addView(secondary);}
  r.addView(words,new LinearLayout.LayoutParams(0,-2,1));group.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;
 }
 interface Change {void accept(boolean on);}
 Switch toggle(LinearLayout group,String tag,String title,String desc,boolean checked,Change action){
  LinearLayout r=row(group,title,desc);Switch sw=new Switch(a);sw.setTag(tag);sw.setContentDescription(title);sw.setChecked(checked);sw.setShowText(false);sw.setMinWidth(dp(48));sw.setMinimumHeight(dp(48));sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{0xffffffff,dark?0xffd6dddd:0xfffafafa}));sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,dark?0xff545d60:0xffa8b4b7}));r.addView(sw,new LinearLayout.LayoutParams(-2,dp(48)));sw.setOnCheckedChangeListener((v,on)->action.accept(on));return sw;
 }
 void link(LinearLayout g,String tag,String title,String desc,Runnable action){
  LinearLayout r=row(g,title,desc);r.setTag(tag);ImageView next=new ImageView(a);next.setImageResource(R.drawable.reader_right);next.setColorFilter(muted);r.addView(next,new LinearLayout.LayoutParams(dp(20),dp(20)));r.setFocusable(true);r.setOnClickListener(v->action.run());
 }
 ImageButton icon(int res,String label,boolean selected,Runnable action){
  ImageButton b=new ImageButton(a);b.setImageResource(res);b.setColorFilter(selected?(dark?0xff15252a:0xffffffff):ink);b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x226e9da5),bg(selected?accent:card,selected?0:line,12),null));b.setContentDescription(label);b.setSelected(selected);b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);b.setOnClickListener(v->action.run());return b;
 }
 void theme(LinearLayout g,String title,boolean selectedDark,Change on){
  LinearLayout r=row(g,title,"");ImageButton[] controls=new ImageButton[2];
  controls[0]=icon(R.drawable.settings_sun,"Tema claro",!selectedDark,()->on.accept(false));
  controls[1]=icon(R.drawable.settings_moon,"Tema escuro",selectedDark,()->on.accept(true));
  for(int i=0;i<2;i++){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(48),dp(48));p.setMarginStart(dp(8));r.addView(controls[i],p);}
 }
 void palette(LinearLayout g){
  LinearLayout r=row(g,"Cor de destaque","");String[] keys={"blue","green","wine"};String[] names={"Azul profundo","Verde floresta","Vinho"};int[] colors={0xff203743,0xff204a3d,0xff672d3f};String current=a.privacy.getString("palette","blue");
  for(int i=0;i<keys.length;i++){final String key=keys[i];boolean active=key.equals(current);ImageButton dot=new ImageButton(a);dot.setContentDescription(names[i]);dot.setSelected(active);dot.setBackground(bg(colors[i],active?ink:0,24));if(active){dot.setImageResource(R.drawable.product_check);dot.setColorFilter(0xffffffff);}dot.setPadding(dp(12),dp(12),dp(12),dp(12));dot.setOnClickListener(v->{if(!key.equals(current)){a.privacy.edit().putString("palette",key).apply();a.recreate();}});LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(dp(48),dp(48));p.setMarginStart(dp(6));r.addView(dot,p);}
 }
 static void privacy(MainActivity a){
  SettingsUi ui=new SettingsUi(a);a.base("privacyDetail","");a.root.setBackgroundColor(ui.paper);a.heading("Aparência e privacidade");
  LinearLayout appearance=ui.group(a.content,"APARÊNCIA");
  ui.theme(appearance,"Tema do aplicativo",ui.dark,on->{if(on!=ui.dark){a.privacy.edit().putBoolean("dark",on).apply();a.recreate();}});
  ui.palette(appearance);
  ui.link(appearance,"appearance-bible","Leitura da Bíblia","Tamanho da letra e tema",()->a.readingSettings(()->privacy(a)));
  LinearLayout security=ui.group(a.content,"PROTEÇÃO");
  final Switch[] lock={null};
  lock[0]=ui.toggle(security,"privacy-lock","Bloqueio do aplicativo","Senha do aparelho",a.privacy.getBoolean("lock",false),on->{if(on&&(a.keyguard()==null||!a.keyguard().isDeviceSecure())){lock[0].setChecked(false);a.toast("Configure uma senha de tela no Android primeiro.");return;}a.privacy.edit().putBoolean("lock",on).apply();a.applyPrivacy();});
  ui.toggle(security,"privacy-biometric","Biometria","Quando disponível no aparelho",a.privacy.getBoolean("biometric",true),on->a.privacy.edit().putBoolean("biometric",on).apply());
  ui.link(security,"privacy-time","Bloqueio automático","",()->{int[] seconds={0,30,120,300};int index=1;for(int i=0;i<4;i++)if(seconds[i]==a.privacy.getInt("lock_seconds",30))index=i;new AlertDialog.Builder(a).setTitle("Bloquear após sair").setSingleChoiceItems(new String[]{"Imediatamente","30 segundos","2 minutos","5 minutos"},index,(d,i)->{a.privacy.edit().putInt("lock_seconds",seconds[i]).apply();d.dismiss();}).setNegativeButton("Cancelar",null).show();});
  ui.toggle(security,"privacy-capture","Proteção de tela","Impede capturas e prévias; o bloqueio também protege a tela.",a.privacy.getBoolean("secure_screen",false),on->{a.privacy.edit().putBoolean("secure_screen",on).apply();a.applyPrivacy();});
  ui.link(security,"privacy-lock-now","Bloquear agora","",()->{if(a.privacy.getBoolean("lock",false))a.lockScreen();else a.toast("Ative o bloqueio primeiro.");});
  LinearLayout connectivity=ui.group(a.content,"DOWNLOADS");
  ui.toggle(connectivity,"privacy-internet","Permitir downloads e links","Novas conexões do aplicativo; não controla outros apps.",a.privacy.getBoolean("internet",true),on->a.privacy.edit().putBoolean("internet",on).apply());
 }
 static void reading(MainActivity a,Runnable after){
  SettingsUi ui=new SettingsUi(a);LinearLayout form=ui.column();form.setPadding(ui.dp(20),ui.dp(8),ui.dp(20),ui.dp(10));int size=BibleReading.size(a.store.setting("bible_font","20"));boolean[] night={"1".equals(a.store.setting("bible_night","0"))};
  TextView sample=ui.text("Leitura da Bíblia",size,ui.ink,false);sample.setTypeface(Typeface.SERIF);sample.setPadding(ui.dp(16),ui.dp(18),ui.dp(16),ui.dp(18));form.addView(sample);
  Runnable repaint=()->{sample.setTextColor(night[0]?0xffeeeeee:0xff202224);sample.setBackground(ui.bg(night[0]?0xff121212:0xfffcfcfa,ui.line,14));};repaint.run();
  LinearLayout sizeRow=new LinearLayout(a);sizeRow.setGravity(Gravity.CENTER_VERTICAL);sizeRow.setPadding(0,ui.dp(16),0,0);TextView caption=ui.text("Tamanho da letra",14,ui.ink,true);sizeRow.addView(caption,new LinearLayout.LayoutParams(0,-2,1));TextView value=ui.text(""+size,14,ui.muted,true);sizeRow.addView(value);form.addView(sizeRow);
  SeekBar seek=new SeekBar(a);seek.setMax(16);seek.setProgress(size-16);form.addView(seek);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int progress,boolean user){sample.setTextSize(16+progress);value.setText(""+(16+progress));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
  LinearLayout themes=ui.column();form.addView(themes);Runnable[] render={null};render[0]=()->{themes.removeAllViews();ui.theme(themes,"Tema da leitura",night[0],on->{night[0]=on;repaint.run();render[0].run();});};render[0].run();
  new AlertDialog.Builder(a).setTitle("Aparência da Bíblia").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,i)->{a.store.settingPut("bible_font",""+(16+seek.getProgress()));a.store.settingPut("bible_night",night[0]?"1":"0");after.run();}).show();
 }
 static void welcome(MainActivity a){
  if(a.privacy.getBoolean("initial_privacy_configured",false)||a.locked)return;
  SettingsUi ui=new SettingsUi(a);LinearLayout box=ui.column();box.setTag("initial-privacy");box.setBackground(ui.bg(ui.card,ui.line,16));box.setPadding(ui.dp(14),ui.dp(12),ui.dp(14),ui.dp(12));
  box.addView(ui.text("Configure sua privacidade",18,ui.ink,true));TextView note=ui.text("Você pode alterar estas escolhas depois.",13,ui.muted,false);note.setPadding(0,ui.dp(4),0,ui.dp(8));box.addView(note);
  boolean[] capture={a.privacy.getBoolean("secure_screen",false)},internet={a.privacy.getBoolean("internet",true)};
  LinearLayout controls=ui.column();box.addView(controls);
  ui.toggle(controls,"initial-capture","Proteção de tela","Bloquear capturas e prévias",capture[0],on->capture[0]=on);
  ui.toggle(controls,"initial-download","Permitir downloads","",internet[0],on->internet[0]=on);
  LinearLayout actions=new LinearLayout(a);box.addView(actions);
  Button skip=a.modern.compactTab("Agora não",()->{a.privacy.edit().putBoolean("initial_privacy_configured",true).apply();a.home();});
  Button save=a.modern.compactTab("Salvar",()->{a.privacy.edit().putBoolean("secure_screen",capture[0]).putBoolean("internet",internet[0]).putBoolean("initial_privacy_configured",true).apply();a.applyPrivacy();a.home();});
  SermonWorkspace.pair(a,actions,skip,save,0,0,true,false);
  a.content.addView(box,a.cardParams());
 }
}
