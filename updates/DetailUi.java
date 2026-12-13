package br.com.cadernobiblico.pro;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Shared compact list style for secondary screens; all content stays local. */
final class DetailUi {
 final MainActivity a;
 final boolean dark;
 final int ink,muted,card,line,accent;
 DetailUi(MainActivity a){this.a=a;dark=a.privacy.getBoolean("dark",false);ink=dark?0xffedf1f1:0xff203743;muted=dark?0xffb7c0c3:0xff637176;card=dark?0xff24292b:0xffffffff;line=dark?0xff434e51:0xffdfe4e5;accent=dark?0xff91b6be:0xff203743;}
 int dp(int n){return a.dp(n);}
 TextView text(String s,int size,int color,boolean bold){TextView t=a.text(s,size,color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
 LinearLayout column(){LinearLayout l=new LinearLayout(a);l.setOrientation(1);return l;}
 LinearLayout group(LinearLayout host,String title){
  if(!title.isEmpty()){TextView h=text(title,13,muted,true);h.setPadding(dp(4),dp(16),0,dp(7));host.addView(h);}
  LinearLayout g=column();g.setBackground(SermonWorkspace.surface(a,card,line,16));g.setPadding(dp(12),0,dp(12),0);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(10);host.addView(g,p);return g;
 }
 void divider(LinearLayout g){if(g.getChildCount()>0){View v=new View(a);v.setBackgroundColor(line);g.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}}
 void row(LinearLayout g,String icon,String title,String sub,Runnable action){
  divider(g);LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);r.setMinimumHeight(dp(60));r.setPadding(0,dp(10),0,dp(10));
  ImageView glyph=new ImageView(a);glyph.setImageResource(a.iconFor(icon));glyph.setColorFilter(accent);glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(24),dp(24));ip.setMarginEnd(dp(12));r.addView(glyph,ip);
  LinearLayout words=column();words.addView(text(title,16,ink,true));if(!sub.isEmpty()){TextView s=text(sub,13,muted,false);s.setPadding(0,dp(3),dp(6),0);words.addView(s);}r.addView(words,new LinearLayout.LayoutParams(0,-2,1));
  if(action!=null){ImageView arrow=new ImageView(a);arrow.setImageResource(R.drawable.reader_right);arrow.setColorFilter(muted);arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);r.addView(arrow,new LinearLayout.LayoutParams(dp(18),dp(18)));r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18547b82),null,SermonWorkspace.surface(a,0xffffffff,0,10)));r.setFocusable(true);r.setOnClickListener(v->action.run());}
  g.addView(r,new LinearLayout.LayoutParams(-1,-2));
 }
 void caption(LinearLayout host,String value){TextView t=text(value,13,muted,false);t.setLineSpacing(dp(2),1.05f);t.setPadding(dp(2),dp(2),dp(2),dp(10));host.addView(t);}
 EditText search(String hint){EditText q=new EditText(a);q.setHint(hint);q.setSingleLine(true);q.setTextSize(16);q.setTextColor(ink);q.setHintTextColor(muted);q.setPadding(dp(14),dp(10),dp(14),dp(10));q.setBackground(SermonWorkspace.surface(a,card,line,14));q.setMinimumHeight(dp(48));return q;}
 void focus(){a.content.setFocusableInTouchMode(true);a.content.requestFocus();}
 static void library(MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("studyLibrary","");a.heading("Biblioteca de estudos");
  EditText q=ui.search("Pesquisar assunto");q.setTag("study-library-query");a.content.addView(q);
  String[] options=new String[StudyLibrary.CATEGORIES.length+1];options[0]="Todas as categorias";System.arraycopy(StudyLibrary.CATEGORIES,0,options,1,StudyLibrary.CATEGORIES.length);
  Spinner filter=new Spinner(a);ArrayAdapter<String> ad=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,options);ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(ad);filter.setMinimumHeight(ui.dp(48));filter.setTag("study-library-category");a.content.addView(filter);
  LinearLayout result=ui.column();result.setTag("study-library-results");a.content.addView(result);
  Runnable render=()->{result.removeAllViews();int selected=filter.getSelectedItemPosition();List<StudyLibrary.Entry> items=StudyLibrary.search(q.getText().toString(),selected<=0?null:options[selected]);ui.caption(result,items.size()+" "+(items.size()==1?"estudo":"estudos"));LinkedHashMap<String,List<StudyLibrary.Entry>> categories=new LinkedHashMap<>();for(StudyLibrary.Entry e:items)categories.computeIfAbsent(e.category,k->new ArrayList<>()).add(e);for(Map.Entry<String,List<StudyLibrary.Entry>> entry:categories.entrySet()){LinearLayout group=ui.group(result,entry.getKey());for(StudyLibrary.Entry e:entry.getValue())ui.row(group,"studyLibrary",e.title,e.refs,()->a.showStudy(e,false));}if(items.isEmpty())ui.caption(result,"Nenhum estudo encontrado.");};
  a.modern.watch(q,render);filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int i,long id){render.run();}public void onNothingSelected(AdapterView<?> p){}});render.run();
  ui.caption(a.content,"Notas introdutórias baseadas na narrativa bíblica, não em pesquisa arqueológica independente. Confira as referências no contexto.");ui.focus();
 }
 static void words(MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("words","");a.heading("Estudo de palavras");EditText q=ui.search("Palavra, significado ou Strong");q.setTag("word-query");a.content.addView(q);
  LinearLayout group=ui.group(a.content,"");ui.row(group,"download","Léxico complementar","Importar arquivo autorizado",a.eleven::lexicon);
  LinearLayout results=ui.column();results.setTag("word-results");a.content.addView(results);
  Runnable render=()->{results.removeAllViews();List<WordStudies.Entry> items=WordStudies.search(q.getText().toString());if(items.isEmpty()){ui.caption(results,"Nenhuma palavra encontrada.");return;}String previous="";LinearLayout g=null;for(WordStudies.Entry e:items){String language=e.code.startsWith("H")?"Hebraico":"Grego";if(g==null||!language.equals(previous)){g=ui.group(results,language);previous=language;}ui.row(g,"bible",e.word+"  "+e.reading,e.code+"\n"+e.gloss+"\n"+e.refs,()->a.referencePicker(References.find(e.refs),false));}};
  a.modern.watch(q,render);render.run();ui.caption(a.content,"Glossário introdutório. Não é uma concordância completa; confirme os sentidos no contexto.");ui.focus();
 }
 static void atlas(MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("atlas","");a.heading("Atlas bíblico");LinearLayout map=ui.group(a.content,"");AtlasView view=new AtlasView(a);view.setTag("atlas-schematic");map.addView(view,new LinearLayout.LayoutParams(-1,ui.dp(320)));ui.caption(map,"Esquema de localização relativa, sem escala nem fronteiras históricas.");
  LinearLayout places=ui.group(a.content,"Localidades");for(int i=0;i<AtlasView.NAMES.length;i++){final String name=AtlasView.NAMES[i],ref=AtlasView.REFS[i];ui.row(places,"atlas",name,ref,()->a.referencePicker(References.find(ref),false));}
 }
 static void ministry(StudySeven seven,MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("sevenPanel","");a.heading("Ministério");LinearLayout summary=ui.group(a.content,"Resumo");
  ui.row(summary,"notes","Pregações",String.valueOf(seven.count("SELECT count(*) FROM notes WHERE "+Store.ACTIVE))+" ativas",a::notes);
  ui.row(summary,"recording","Ministrações",String.valueOf(seven.count("SELECT count(*) FROM sermon_events"))+" registradas",null);
  LinearLayout actions=ui.group(a.content,"Organizar");ui.row(actions,"plan","Agenda",String.valueOf(seven.count("SELECT count(*) FROM settings WHERE key LIKE 'plus.agenda.%'"))+" compromissos",()->a.plus.records("agenda"));
  ui.row(actions,"studyLibrary","Aulas EBD","Materiais e registros",()->a.six.records(StudySixTools.TYPES[2]));
 }
 static void maintenance(StudyNine nine,MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("nineMaintenance","");a.heading("Manutenção");
  LinearLayout common=ui.group(a.content,"Cuidados com seus dados");ui.row(common,"backup","Backup e restauração","Proteja livros e estudos",a::backup);ui.row(common,"folder","Armazenamento","Espaço utilizado e arquivos",a.thirteen::health);ui.row(common,"security","Verificar integridade","Consulta sem alterar seus dados",nine::audit);
  LinearLayout prefs=ui.group(a.content,"Desempenho");Switch sw=new Switch(a);sw.setText("Pesquisa econômica");sw.setTextColor(ui.ink);sw.setChecked(nine.lite());sw.setMinHeight(ui.dp(52));sw.setPadding(ui.dp(4),0,ui.dp(4),0);sw.setOnCheckedChangeListener((v,on)->a.privacy.edit().putBoolean("nine.lite",on).apply());prefs.addView(sw);ui.caption(prefs,"Limita o volume das buscas, sem excluir conteúdo.");
  LinearLayout advanced=a.beginGroup("Diagnóstico e recuperação",false);LinearLayout g=ui.group(a.content,"");ui.row(g,"folder","Arquivos internos","",nine::inventory);ui.row(g,"info","Diagnóstico do aparelho","",a.seven::diagnostics);ui.row(g,"tools","Compatibilidade","",a.twelve::compatibility);ui.row(g,"tools","Verificação de conteúdo","",()->StudySixteen.menu(a));ui.row(g,"history","Recuperar rascunho de projeto","",a.eight::recover);ui.row(g,"security","Permissões do Android","",()->a.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+a.getPackageName()))));a.endGroup(advanced);
 }
 static void audioButton(MainActivity a,Button button,boolean stop){
  SermonWorkspace.styleAction(a,button,stop?R.drawable.audio_stop:R.drawable.product_mic,!stop,false);
 }
}
