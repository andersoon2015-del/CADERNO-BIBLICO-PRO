package br.com.cadernobiblico.pro;

import android.app.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.time.LocalDate;
import java.util.*;

/** Private diary; uses the existing schema and validation, never public search. */
final class JournalUi {
 final MainActivity a;final Journal journal;
 JournalUi(MainActivity a,Journal journal){this.a=a;this.journal=journal;}
 static String label(String kind){return kind.equals("Devocional")?"Reflexão":kind;}
 static String[] labels={"Reflexão","Pedido de oração","Testemunho","Estudo pessoal"};
 void field(LinearLayout host,String title,View v){TextView h=a.text(title,14,a.NAVY);h.setTypeface(null,Typeface.BOLD);h.setPadding(0,a.dp(14),0,a.dp(6));host.addView(h);host.addView(v,new LinearLayout.LayoutParams(-1,-2));}
 void open(){
  a.base("journal","");a.heading("Diário espiritual");
  LinearLayout actions=new LinearLayout(a);Button note=a.modern.compactTab("Novo registro",()->edit(0,JournalTools.KINDS[0],"","",LocalDate.now().toString(),"","")),prayer=a.modern.compactTab("Pedido de oração",()->edit(0,JournalTools.KINDS[1],"","",LocalDate.now().toString(),"",""));
  SermonWorkspace.pair(a,actions,note,prayer,R.drawable.product_pen,R.drawable.product_heart,false,false);a.content.addView(actions);
  EditText search=new EditText(a);search.setSingleLine(true);search.setHint("Buscar registro");a.modern.styleSearch(search);a.content.addView(search,new LinearLayout.LayoutParams(-1,a.dp(48)));
  Spinner filter=new Spinner(a);String[] names={"Todos","Pedidos pendentes","Pedidos respondidos","Testemunhos","Reflexões","Estudos"};String[] values={"Todos","Orações pendentes","Orações respondidas","Testemunho","Devocional","Estudo pessoal"};
  ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);filter.setAdapter(adapter);filter.setMinimumHeight(a.dp(48));a.content.addView(filter);
  LinearLayout results=new LinearLayout(a);results.setOrientation(1);a.content.addView(results);
  Runnable render=()->{results.removeAllViews();try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,kind,title,body,entry_date,refs,answered_date FROM journal ORDER BY entry_date DESC,updated DESC,id DESC",null)){
   while(c.moveToNext()){long id=c.getLong(0);String kind=c.getString(1),title=c.getString(2),body=c.getString(3),date=c.getString(4),refs=c.getString(5),answered=c.getString(6);
    if(!JournalTools.matches(values[Math.max(0,filter.getSelectedItemPosition())],search.getText().toString(),kind,answered,title,body,date,refs,answered))continue;
    LinearLayout item=a.panel(a.surface());item.setPadding(a.dp(14),a.dp(12),a.dp(14),a.dp(12));
    TextView h=a.text(title,17,a.NAVY);h.setTypeface(null,Typeface.BOLD);item.addView(h);TextView excerpt=a.text(body,15,a.NAVY);excerpt.setMaxLines(2);excerpt.setEllipsize(TextUtils.TruncateAt.END);item.addView(excerpt);
    String state=kind.equals(JournalTools.KINDS[1])?(answered.isEmpty()?" · Pendente":" · Respondida"):"";TextView sub=a.text(label(kind)+state+" · "+date,12,a.NAVY);sub.setAlpha(.75f);sub.setPadding(0,a.dp(6),0,0);item.addView(sub);
    item.setOnClickListener(v->edit(id,kind,title,body,date,refs,answered));item.setFocusable(true);results.addView(item,a.cardParams());
   }
  }if(results.getChildCount()==0)results.addView(a.text("Seus registros aparecerão aqui.",15,a.NAVY));};
  a.modern.watch(search,render);filter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> parent,View v,int p,long id){render.run();}public void onNothingSelected(AdapterView<?> p){}});render.run();a.content.setFocusableInTouchMode(true);a.content.requestFocus();
 }
 Button dateButton(String initial,java.util.function.Consumer<String> change){
  final String[] selected={initial};Button b=a.modern.compactTab(initial,()->{});SermonWorkspace.styleAction(a,b,R.drawable.product_history,false,false);
  b.setOnClickListener(v->{LocalDate d;try{d=LocalDate.parse(selected[0]);}catch(Exception ex){d=LocalDate.now();}new DatePickerDialog(a,(picker,y,m,day)->{selected[0]=LocalDate.of(y,m+1,day).toString();b.setText(selected[0]);change.accept(selected[0]);},d.getYear(),d.getMonthValue()-1,d.getDayOfMonth()).show();});return b;
 }
 EditText input(String hint,String value,boolean multiline){EditText e=new EditText(a);e.setText(value);e.setHint(hint);e.setTextColor(a.NAVY);e.setTextSize(multiline?18:16);e.setSingleLine(!multiline);e.setGravity(Gravity.TOP|Gravity.START);e.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(12));e.setBackground(SermonWorkspace.surface(a,a.surface(),a.privacy.getBoolean("dark",false)?0xff536064:0xffd6ddde,14));if(multiline){e.setMinHeight(a.dp(200));e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);}return e;}
 void edit(long id,String kind,String title,String body,String date,String refs,String answered){
  a.base("journalEdit","");a.heading(id==0?"Novo registro":"Editar registro");
  LinearLayout host=a.content;Spinner type=new Spinner(a);type.setTag("journal-kind");ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);type.setAdapter(adapter);type.setSelection(Math.max(0,Arrays.asList(JournalTools.KINDS).indexOf(kind)));type.setMinimumHeight(a.dp(48));field(host,"Tipo de registro",type);
  String[] day={date},response={answered};
  Button dateInput=dateButton(date,x->day[0]=x);field(host,"Data",dateInput);
  EditText t=input("Ex.: Oração pela família",title,false);t.setTag("journal-title");field(host,"Título",t);
  EditText b=input("Escreva o que aconteceu, seu pedido ou reflexão…",body,true);b.setTag("journal-body");field(host,"Registro",b);
  EditText r=input("Ex.: Filipenses 4:6",refs,false);field(host,"Referência bíblica (opcional)",r);
  TextView consult=a.text("Consultar referências",14,a.NAVY);consult.setPadding(a.dp(8),a.dp(12),a.dp(8),a.dp(12));consult.setMinHeight(a.dp(48));consult.setOnClickListener(v->StudyFlow.dialog(a,r.getText().toString(),null));host.addView(consult);
  LinearLayout prayer=new LinearLayout(a);prayer.setOrientation(1);prayer.setTag("journal-prayer-status");Switch state=new Switch(a);state.setText("Oração respondida");state.setChecked(!answered.isEmpty());state.setMinHeight(a.dp(48));prayer.addView(state);Button answeredDate=dateButton(answered.isEmpty()?LocalDate.now().toString():answered,x->response[0]=x);prayer.addView(answeredDate);answeredDate.setVisibility(state.isChecked()?View.VISIBLE:View.GONE);
  state.setOnCheckedChangeListener((v,on)->{response[0]=on?LocalDate.now().toString():"";answeredDate.setText(on?response[0]:"");answeredDate.setVisibility(on?View.VISIBLE:View.GONE);});host.addView(prayer);
  type.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> parent,View v,int pos,long selected){prayer.setVisibility(pos==1?View.VISIBLE:View.GONE);}public void onNothingSelected(AdapterView<?> p){}});prayer.setVisibility(type.getSelectedItemPosition()==1?View.VISIBLE:View.GONE);
  if(id!=0){TextView remove=a.text("Excluir registro",14,0xffb44b4b);remove.setPadding(0,a.dp(14),0,a.dp(14));remove.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("Excluir registro?").setMessage("Esta ação não pode ser desfeita.").setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(d,i)->{a.store.getWritableDatabase().delete("journal","id=?",new String[]{""+id});open();}).show());host.addView(remove);}
  LinearLayout footer=new LinearLayout(a);Button back=a.modern.compactTab("Cancelar",()->journal.confirmLeave(this::open)),save=a.modern.compactTab("Salvar",()->{try{int k=Math.max(0,type.getSelectedItemPosition());a.store.saveJournal(id,JournalTools.KINDS[k],t.getText().toString(),b.getText().toString(),day[0],r.getText().toString(),k==1?response[0]:"");a.toast("Registro salvo.");open();}catch(Exception ex){a.fail(ex);}});save.setTag("journal-save");SermonWorkspace.pair(a,footer,back,save,0,R.drawable.product_save,true,false);SermonWorkspace.footer(a,footer);a.root.addView(footer,new LinearLayout.LayoutParams(-1,-2));host.setFocusableInTouchMode(true);host.requestFocus();
 }
}
