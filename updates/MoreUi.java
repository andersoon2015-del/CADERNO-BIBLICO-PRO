package br.com.cadernobiblico.pro;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

/** Entry points for study, with maintenance and setup kept in settings. */
final class MoreUi {
 final MainActivity a;
 final int ink,muted,paper,surface,line;
 MoreUi(MainActivity a){
  this.a=a;boolean dark=a.privacy.getBoolean("dark",false);
  ink=dark?0xfff1f1ef:0xff20262a;muted=dark?0xffb4b9ba:0xff626a6d;
  paper=dark?0xff141617:0xfff8f8f6;surface=dark?0xff202425:Color.WHITE;line=dark?0xff34393a:0xffe9eae7;
 }
 int dp(int n){return a.dp(n);}
 GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 static void show(MainActivity a){new MoreUi(a).main();}
 static void settings(MainActivity a){new MoreUi(a).preferences();}
 void start(String screen,String title,String subtitle){
  a.base(screen,"");a.root.setBackgroundColor(paper);
  a.content.setPadding(dp(2),dp(2),dp(2),dp(18));
  TextView name=a.text(title,27,ink);name.setTypeface(null,Typeface.BOLD);name.setPadding(dp(4),dp(4),dp(4),dp(4));a.content.addView(name);
  if(!subtitle.isEmpty()){TextView caption=a.text(subtitle,15,muted);caption.setPadding(dp(4),0,dp(4),dp(12));a.content.addView(caption);}
 }
 LinearLayout group(String title){
  TextView h=a.text(title,13,muted);h.setTypeface(null,Typeface.BOLD);h.setPadding(dp(4),dp(16),0,dp(7));a.content.addView(h);
  LinearLayout l=new LinearLayout(a);l.setOrientation(1);l.setBackground(shape(surface,14));l.setClipToOutline(true);a.content.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;
 }
 void item(LinearLayout group,String tag,String icon,String title,String subtitle,Runnable run){
  if(group.getChildCount()>0){View rule=new View(a);rule.setBackgroundColor(line);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,dp(1));rp.setMargins(dp(56),0,dp(10),0);group.addView(rule,rp);}
  LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(10),dp(10),dp(10));row.setMinimumHeight(dp(64));row.setTag(tag);
  ImageView iv=a.dashboardIcon(icon,ink);iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);row.addView(iv,new LinearLayout.LayoutParams(dp(25),dp(25)));
  LinearLayout words=new LinearLayout(a);words.setOrientation(1);words.setPadding(dp(12),0,dp(8),0);
  TextView name=a.text(title,16,ink);name.setTypeface(null,Typeface.BOLD);words.addView(name);
  if(!subtitle.isEmpty()){TextView desc=a.text(subtitle,12,muted);words.addView(desc);}
  row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
  ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.reader_right);arrow.setColorFilter(muted);arrow.setPadding(dp(5),dp(5),dp(5),dp(5));row.addView(arrow,new LinearLayout.LayoutParams(dp(24),dp(24)));
  row.setContentDescription(title+(subtitle.isEmpty()?"":". "+subtitle));row.setFocusable(true);row.setOnClickListener(v->run.run());
  android.util.TypedValue ripple=new android.util.TypedValue();if(a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true))row.setBackgroundResource(ripple.resourceId);
  group.addView(row,new LinearLayout.LayoutParams(-1,-2));
 }
 void main(){
  start("nineMenu","Mais","Estudo, oração e preparação da Palavra.");
  LinearLayout study=group("ESTUDO BÍBLICO");
  item(study,"more-study","studyLibrary","Ferramentas de estudo","Passagens, pesquisa e formação bíblica",this::study);
  item(study,"more-plan","plan","Plano de estudo e leitura","Organize sua rotina de estudos",this::plans);
  item(study,"more-journal","journal","Diário e oração","Registre suas reflexões e pedidos",a.journal::open);
  LinearLayout ministry=group("MINISTÉRIO");
  item(ministry,"more-prepare","prepare","Preparar mensagem","Organize suas ideias e esboços",a.seven::guided);
  item(ministry,"more-ministry","notes","Recursos de ministração","Gravações e painel ministerial",this::ministry);
  LinearLayout app=group("APLICATIVO");
  item(app,"more-settings","tools","Configurações e privacidade","Aparência, conteúdo e segurança",a::privacySettings);
  item(app,"more-about","bible","Sobre o aplicativo","Conheça o projeto",a::about);
 }
 void study(){
  start("moreStudy","Ferramentas de estudo","");
  LinearLayout g=group("EXPLORAR A PALAVRA");
  item(g,"study-passage","bible","Estudo por passagem","Contexto, exegese e referências",a.five::askPassage);
  item(g,"study-search","contextSearch","Pesquisa bíblica","Consulte materiais e textos",()->a.twelve.search(""));
  item(g,"study-assistant","studyLibrary","Assistente bíblico","Consulte seu acervo local",a.nine::assistant);
  item(g,"study-ongoing","studyLibrary","Continuar estudos","Retome seus projetos",a.thirteen::ongoing);
  item(g,"study-theology","studyLibrary","Formação teológica","Estudos e materiais organizados",a.six::menu);
  item(g,"study-collection","library","Acervo bíblico ampliado","Guias e referências",a.eleven::menu);
 }
 void plans(){
  start("morePlans","Plano de estudo e leitura","");
  LinearLayout g=group("ORGANIZAÇÃO PESSOAL");
  item(g,"plan-reading","plan","Plano de leitura","Acompanhe seu progresso",a::readingPlan);
  item(g,"plan-projects","studyLibrary","Projetos de estudo","Organize passagens e anotações",a.eight::menu);
  item(g,"plan-devotional","journal","Devocional","Reflexão para o dia",a.ten::daily);
  item(g,"plan-profile","tools","Rotina e acessibilidade","Preferências e recursos pessoais",a.ten::menu);
 }
 void ministry(){
  start("moreMinistry","Recursos de ministração","");
  LinearLayout g=group("MENSAGENS");
  item(g,"ministry-recordings","notes","Gravações","Ouça e organize gravações",()->a.audio.open(0));
  item(g,"ministry-panel","notes","Painel ministerial","Acompanhe suas mensagens",a.seven::panel);
 }
 void preferences(){
  start("privacy","Configurações e privacidade","");
  LinearLayout personal=group("PREFERÊNCIAS");
  item(personal,"settings-privacy","tools","Aparência e segurança","Tema, bloqueio e permissões",a::privacyDetail);
  item(personal,"settings-reading","bible","Preferências da Bíblia","Fonte e leitura",()->a.readingSettings(a::privacySettings));
  LinearLayout data=group("CONTEÚDO E ARQUIVOS");
  item(data,"settings-downloads","bible","Bíblias e conteúdos","Traduções, instalação e downloads",a::downloads);
  item(data,"settings-collections","library","Gerenciar acervos","Importações e fontes",()->StudyFourteen.menu(a));
  item(data,"settings-storage","library","Armazenamento local","Espaço ocupado no aparelho",a::storageInfo);
  item(data,"settings-backup","tools","Backup e restauração","Proteja seus estudos",a::backup);
  LinearLayout advanced=group("RECURSOS AVANÇADOS");
  item(advanced,"settings-maintenance","tools","Manutenção e diagnóstico","Verificar arquivos, falhas e compatibilidade",a.nine::maintenance);
  item(advanced,"settings-advanced","tools","Ferramentas avançadas","Módulos adicionais de estudo",a::toolsMenu);
  item(advanced,"settings-dashboard","home","Painel completo","Atalhos personalizados e recursos anteriores",a::homeDetailed);
 }
}
