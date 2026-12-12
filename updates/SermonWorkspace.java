package br.com.cadernobiblico.pro;

import android.app.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.Color;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Keeps the existing editor actions, while separating editing from reading. */
final class SermonWorkspace {
 static void collect(View v,List<Button> buttons){
  if(v instanceof Button){buttons.add((Button)v);return;}
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),buttons);}
 }
 static void detach(View v){if(v.getParent() instanceof ViewGroup)((ViewGroup)v.getParent()).removeView(v);}
 static void choose(MainActivity a,String title,List<Button> buttons){
  if(buttons.isEmpty()){a.toast("Nenhuma ferramenta disponível.");return;}
  String[] labels=new String[buttons.size()];for(int i=0;i<labels.length;i++)labels[i]=buttons.get(i).getText().toString();
  new AlertDialog.Builder(a).setTitle(title).setItems(labels,(d,i)->buttons.get(i).performClick()).setNegativeButton("Fechar",null).show();
 }
 static void compact(MainActivity a){
  LinearLayout host=a.content;ArrayList<Button> old=new ArrayList<>();collect(host,old);
  String[] groups={"Formatação","Organização do esboço","Referências e Bíblia","Assistentes e revisão","Ministração","Exportar e compartilhar","Pastas, situação e histórico"};
  ArrayList<ArrayList<Button>> tools=new ArrayList<>();for(String name:groups)tools.add(new ArrayList<>());
  Button organize=null,pulpit=null;
  for(Button b:old){
   String s=b.getText().toString();String low=Organizer.fold(s);
   if(s.startsWith("+  ")||s.startsWith("−  ")||s.startsWith("Salvar e voltar"))continue;
   if(s.equals("Abrir modo púlpito")){pulpit=b;continue;}
   if(s.startsWith("Organizar e identificar")){organize=b;continue;}
   int g=3;
   if(Arrays.asList("Negrito","Itálico","Sublinhado","Azul","Vermelho","Verde","Remover formatação").contains(s)||s.startsWith("Editor separado"))g=0;
   else if(low.contains("reorganizar")||low.contains("roteiro")||low.contains("frases de destaque"))g=1;
   else if(low.contains("referencias")||low.contains("biblia")||low.contains("temas relacionados"))g=2;
   else if(low.contains("teleprompter")||low.contains("gravac")||low.contains("mensagem pregada")||low.contains("ministracoes"))g=4;
   else if(low.contains("exportar")||low.contains("compartilhar")||low.contains("conectar pregacao"))g=5;
   else if(low.contains("pasta")||low.contains("versao")||low.contains("versoes")||low.contains("duplicar")||low.contains("lixeira"))g=6;
   tools.get(g).add(b);
  }
  detach(a.titleEdit);detach(a.bodyEdit);detach(a.outlineEdit);host.removeAllViews();
  a.heading("Editar pregação");host.addView(a.titleEdit,new LinearLayout.LayoutParams(-1,-2));
  LinearLayout tabs=new LinearLayout(a);Button original=a.modern.compactTab("Texto",()->{}),outline=a.modern.compactTab("Esboço",()->{});
  tabs.addView(original,new LinearLayout.LayoutParams(0,a.dp(44),1));tabs.addView(outline,new LinearLayout.LayoutParams(0,a.dp(44),1));host.addView(tabs);
  a.bodyEdit.setTag("sermon-edit-original");a.outlineEdit.setTag("sermon-edit-outline");
  host.addView(a.bodyEdit,new LinearLayout.LayoutParams(-1,-2));host.addView(a.outlineEdit,new LinearLayout.LayoutParams(-1,-2));
  Runnable textTab=()->{a.bodyEdit.setVisibility(View.VISIBLE);a.outlineEdit.setVisibility(View.GONE);a.modern.styleTab(original,true);a.modern.styleTab(outline,false);};
  Runnable outlineTab=()->{a.bodyEdit.setVisibility(View.GONE);a.outlineEdit.setVisibility(View.VISIBLE);a.modern.styleTab(original,false);a.modern.styleTab(outline,true);};
  original.setOnClickListener(v->textTab.run());outline.setOnClickListener(v->outlineTab.run());
  if(a.outlineEdit.length()>0)outlineTab.run();else textTab.run();
  LinearLayout action=new LinearLayout(a);
  final Button organizer=organize;
  Button arrange=a.modern.compactTab("Organizar",()->{if(organizer!=null){organizer.performClick();outlineTab.run();}});arrange.setTag("sermon-organize");
  Button more=a.modern.compactTab("Ferramentas",()->new AlertDialog.Builder(a).setTitle("Ferramentas da pregação").setItems(groups,(d,i)->{if(i==0)textTab.run();choose(a,groups[i],tools.get(i));}).setNegativeButton("Fechar",null).show());more.setTag("sermon-tools");
  action.addView(arrange,new LinearLayout.LayoutParams(0,a.dp(44),1));action.addView(more,new LinearLayout.LayoutParams(0,a.dp(44),1));host.addView(action);
  LinearLayout bottom=new LinearLayout(a);bottom.setPadding(0,a.dp(6),0,0);
  Button save=a.modern.compactTab("Salvar",()->{long id=a.persistedSermon();if(id>0){a.toast("Pregação salva");preview(a,id);} });save.setTag("sermon-save");
  final Button launch=pulpit;
  Button preach=a.modern.compactTab("Pregar",()->{if(launch!=null)launch.performClick();});preach.setTag("sermon-open-pulpit");a.modern.styleTab(preach,true);
  bottom.addView(save,new LinearLayout.LayoutParams(0,a.dp(48),1));bottom.addView(preach,new LinearLayout.LayoutParams(0,a.dp(48),1));a.root.addView(bottom,new LinearLayout.LayoutParams(-1,-2));
  host.setFocusableInTouchMode(true);host.requestFocus();
 }
 static void preview(MainActivity a,long id){
  String title,body,outline,folder,tags,status;boolean fav;
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT n.title,n.body,n.outline,COALESCE(m.folder,''),COALESCE(m.tags,''),COALESCE(m.status,'Rascunho'),COALESCE(m.favorite,0) FROM notes n LEFT JOIN sermon_meta m ON n.id=m.note_id WHERE n.id=? AND COALESCE(m.trashed,0)=0",new String[]{""+id})){
   if(!c.moveToFirst()){a.notes();return;}title=c.getString(0);body=c.getString(1);outline=c.getString(2);folder=c.getString(3);tags=c.getString(4);status=c.getString(5);fav=c.getInt(6)!=0;
  }
  a.base("sermonPreview","");a.noteId=id;
  LinearLayout header=new LinearLayout(a);header.setGravity(Gravity.CENTER_VERTICAL);a.modern.title(title.trim().isEmpty()?"Pregação":title,header);
  TextView more=a.modern.more(header,"Opções da pregação",()->{});a.content.addView(header);
  more.setOnClickListener(v->a.modern.menu(more,new String[]{status.equals("Finalizada")?"Marcar como rascunho":"Marcar como pronta","Compartilhar esboço","Editar e organizar"},new Runnable[]{
   ()->{a.store.setMeta(id,folder,tags,status.equals("Finalizada")?"Rascunho":"Finalizada",fav);preview(a,id);},
   ()->a.startActivity(android.content.Intent.createChooser(new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,title+"\n\n"+(outline.trim().isEmpty()?body:outline)),"Compartilhar pregação")),
   ()->a.editor(id,title,body,outline)
  }));
  TextView state=a.text(status.equals("Finalizada")?"Pronta para pregar":"Rascunho salvo",13,a.NAVY);state.setAlpha(.75f);a.content.addView(state);
  TextView reading=new TextView(a);reading.setTag("sermon-preview-text");reading.setText(SermonView.styled(a,id,body,outline.trim().isEmpty()?body:outline));reading.setTextColor(a.NAVY);reading.setTypeface(Typeface.SERIF);reading.setTextSize(20);reading.setLineSpacing(a.dp(6),1.13f);reading.setPadding(0,a.dp(16),0,a.dp(16));a.content.addView(reading);
  LinearLayout bottom=new LinearLayout(a);
  Button edit=a.modern.compactTab("Editar",()->a.editor(id,title,body,outline));edit.setTag("sermon-preview-edit");
  Button preach=a.modern.compactTab("Pregar",()->SermonView.showSaved(a,id,title,body,outline,outline.trim().isEmpty()?body:outline,true));preach.setTag("sermon-preview-pulpit");a.modern.styleTab(preach,true);
  bottom.addView(edit,new LinearLayout.LayoutParams(0,a.dp(48),1));bottom.addView(preach,new LinearLayout.LayoutParams(0,a.dp(48),1));a.root.addView(bottom);
 }
 static void focus(MainActivity a,TextView reading,int offset,boolean dark){
  CharSequence text=reading.getText();if(text.length()==0)return;String plain=text.toString();offset=Math.max(0,Math.min(offset,plain.length()-1));int start=plain.lastIndexOf("\n",offset-1)+1,end=plain.indexOf("\n",offset);if(end<0)end=plain.length();
  if(start>=end||plain.substring(start,end).trim().isEmpty())return;
  final CharSequence selected=text.subSequence(start,end);
  Dialog dialog=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
  LinearLayout root=new LinearLayout(a);root.setOrientation(1);root.setPadding(a.dp(20),a.dp(12),a.dp(20),a.dp(16));root.setBackgroundColor(dark?0xff121212:0xfffcfcfa);
  TextView close=new TextView(a);close.setText("‹  Voltar à mensagem");close.setTextColor(dark?Color.WHITE:0xff202224);close.setTextSize(16);close.setPadding(0,a.dp(12),0,a.dp(16));close.setOnClickListener(v->dialog.dismiss());root.addView(close);
  ScrollView scroll=new ScrollView(a);TextView expanded=new TextView(a);expanded.setText(selected);expanded.setTypeface(Typeface.SERIF);expanded.setTextColor(dark?Color.WHITE:0xff202224);expanded.setTextSize(Math.min(44,Math.max(30,a.privacy.getInt("pulpit.font",24)+8)));expanded.setLineSpacing(a.dp(9),1.17f);scroll.addView(expanded);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  dialog.setContentView(root);dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);dialog.show();dialog.getWindow().setLayout(-1,-1);
 }
}
