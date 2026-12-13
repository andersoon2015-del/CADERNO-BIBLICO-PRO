package br.com.cadernobiblico.pro;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.JSONObject;

/** Private, local attendance and agenda. No network or account. */
final class Journey {
 static final String PREFIX="journey.day.";
 static final int[] GOALS={1,7,15,30,60,90,180,365};
 static final int[] LEADS={-1,0,15,30,60,120,1440};
 static final String[] LEAD_NAMES={"Sem lembrete","No horário","15 minutos antes","30 minutos antes","1 hora antes","2 horas antes","1 dia antes"};
 static void visit(MainActivity a){if(a.store==null||a.locked)return;String key=PREFIX+LocalDate.now();if(!"1".equals(a.store.setting(key,"")))a.store.settingPut(key,"1");}
 static SortedSet<LocalDate> days(Store store){
  TreeSet<LocalDate> days=new TreeSet<>();
  try(Cursor c=store.getReadableDatabase().rawQuery("SELECT key FROM settings WHERE key LIKE ? AND value='1'",new String[]{PREFIX+"%"})){
   while(c.moveToNext())try{LocalDate d=LocalDate.parse(c.getString(0).substring(PREFIX.length()));if(!d.isAfter(LocalDate.now()))days.add(d);}catch(Exception ignored){}
  }return days;
 }
 static int streak(Set<LocalDate> days,LocalDate today){LocalDate d=days.contains(today)?today:today.minusDays(1);int count=0;while(days.contains(d)){count++;d=d.minusDays(1);}return count;}
 static int upcoming(Store store){int n=0;try(Cursor c=store.getReadableDatabase().rawQuery("SELECT value FROM settings WHERE key LIKE 'plus.agenda.%'",null)){while(c.moveToNext())try{JSONObject j=new JSONObject(c.getString(0));if(!j.optBoolean("done")&&!LocalDate.parse(j.getString("date")).isBefore(LocalDate.now()))n++;}catch(Exception ignored){}}return n;}
 static void homeHeader(MainActivity a){
  visit(a);DetailUi ui=new DetailUi(a);LinearLayout row=new LinearLayout(a);row.setGravity(Gravity.CENTER_VERTICAL);
  TextView name=ui.text("Início",25,ui.ink,true);row.addView(name,new LinearLayout.LayoutParams(0,a.dp(52),1));
  int count=days(a.store).size(),pending=upcoming(a.store);
  action(a,row,R.drawable.journey_award,"Jornada Bíblica, "+count+" dias",String.valueOf(count),"journey-open",()->show(a));
  action(a,row,R.drawable.journey_bell,"Notificações, "+pending+" compromissos",pending>0?String.valueOf(pending):"","journey-notifications",()->notifications(a));
  a.content.addView(row,new LinearLayout.LayoutParams(-1,-2));
 }
 static void action(MainActivity a,LinearLayout row,int resource,String description,String value,String tag,Runnable run){
  DetailUi ui=new DetailUi(a);LinearLayout item=new LinearLayout(a);item.setGravity(Gravity.CENTER);item.setPadding(a.dp(7),0,a.dp(7),0);item.setMinimumWidth(a.dp(52));item.setMinimumHeight(a.dp(48));item.setTag(tag);item.setContentDescription(description);item.setFocusable(true);item.setOnClickListener(v->run.run());
  ImageView icon=new ImageView(a);icon.setImageResource(resource);icon.setColorFilter(ui.ink);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);item.addView(icon,new LinearLayout.LayoutParams(a.dp(25),a.dp(25)));
  if(!value.isEmpty()){TextView count=ui.text(value,13,ui.ink,true);count.setPadding(a.dp(3),0,0,0);item.addView(count);}
  row.addView(item,new LinearLayout.LayoutParams(-2,a.dp(48)));
 }
 static void show(MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("journey","");a.heading("Jornada Bíblica");SortedSet<LocalDate> days=days(a.store);int total=days.size();
  LinearLayout summary=ui.group(a.content,"Sua caminhada");ui.row(summary,"plan",total+" dias de presença","Dias diferentes de acesso ao aplicativo",null);ui.row(summary,"history",streak(days,LocalDate.now())+" dias consecutivos","Sequência atual",null);
  int next=365;for(int n:GOALS)if(n>total){next=n;break;}
  ProgressBar bar=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(next);bar.setProgress(Math.min(total,next));summary.addView(bar,new LinearLayout.LayoutParams(-1,a.dp(12)));ui.caption(summary,total>=365?"Meta anual alcançada. Continue sua jornada!":"Próxima conquista: "+next+" dias");
  LinearLayout medals=ui.group(a.content,"Conquistas");for(int n:GOALS)ui.row(medals,"plan",n==1?"Primeiro dia":n+" dias",total>=n?"Conquistada":"Ainda não alcançada",null);
  ui.caption(a.content,"Cada dia conta uma única vez. A frequência é um incentivo pessoal, não uma medida de espiritualidade. O histórico começa nesta atualização.");
 }
 static void notifications(MainActivity a){
  DetailUi ui=new DetailUi(a);a.base("journeyNotifications","");a.heading("Notificações");
  LinearLayout g=ui.group(a.content,"Agenda de ministrações");int count=0;
  ArrayList<JSONObject> rows=new ArrayList<>();ArrayList<String> keys=new ArrayList<>();
  try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT key,value FROM settings WHERE key LIKE 'plus.agenda.%' ORDER BY value",null)){while(c.moveToNext())try{JSONObject j=new JSONObject(c.getString(1));if(j.optBoolean("done")||LocalDate.parse(j.getString("date")).isBefore(LocalDate.now()))continue;rows.add(j);keys.add(c.getString(0));}catch(Exception ignored){}}
  ArrayList<Integer> order=new ArrayList<>();for(int i=0;i<rows.size();i++)order.add(i);order.sort(Comparator.comparing(i->rows.get(i).optString("date")+" "+rows.get(i).optString("time")));
  for(int idx:order){JSONObject j=rows.get(idx);String key=keys.get(idx);count++;String date=LocalDate.parse(j.optString("date")).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));String lead=j.has("lead")&&j.optInt("lead",-1)>=0?" · Lembrete configurado":"";ui.row(g,"plan",j.optString("title"),date+" "+j.optString("time")+lead,()->a.plus.editRecord("agenda",key,j));}
  if(count==0)ui.caption(g,"Nenhum compromisso futuro.");
  Button agenda=a.button("Abrir agenda",()->a.plus.records("agenda"));ui.primary(agenda);a.content.addView(agenda,a.cardParams());
  if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)a.addButton("Permitir avisos do Android",()->a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},77));
  ui.caption(a.content,"Os lembretes são locais. O Android pode atrasar a entrega; é necessária permissão para mostrar avisos.");
 }
 static final class AgendaFields{
  final MainActivity a;final EditText date;final TextView time,sermon;final Spinner lead;long note;String token;String chosenTime;
  AgendaFields(MainActivity a,EditText date,JSONObject old){
   this.a=a;this.date=date;DetailUi ui=new DetailUi(a);chosenTime=old.optString("time","09:00");note=old.optLong("note",0);token=old.optString("token","");
   date.setFocusable(false);date.setClickable(true);date.setOnClickListener(v->{LocalDate d;try{d=LocalDate.parse(date.getText().toString());}catch(Exception e){d=LocalDate.now();}new DatePickerDialog(a,(picker,y,m,day)->date.setText(LocalDate.of(y,m+1,day).toString()),d.getYear(),d.getMonthValue()-1,d.getDayOfMonth()).show();});
   LinearLayout g=ui.group(a.content,"Agendamento");
   time=ui.text("Horário: "+chosenTime,16,ui.ink,true);time.setGravity(Gravity.CENTER_VERTICAL);time.setMinHeight(a.dp(48));time.setOnClickListener(v->{LocalTime t;try{t=LocalTime.parse(chosenTime);}catch(Exception e){t=LocalTime.of(9,0);}new TimePickerDialog(a,(picker,h,m)->{chosenTime=String.format(Locale.ROOT,"%02d:%02d",h,m);time.setText("Horário: "+chosenTime);},t.getHour(),t.getMinute(),true).show();});g.addView(time);
   sermon=ui.text("Vincular esboço",16,ui.ink,true);sermon.setMinHeight(a.dp(48));sermon.setGravity(Gravity.CENTER_VERTICAL);sermon.setOnClickListener(v->choose());g.addView(sermon);refresh();
   ui.caption(g,"Lembrete");lead=new Spinner(a);ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_item,LEAD_NAMES);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);lead.setAdapter(adapter);int selected=0;for(int i=0;i<LEADS.length;i++)if(LEADS[i]==old.optInt("lead",-1))selected=i;lead.setSelection(selected);g.addView(lead,new LinearLayout.LayoutParams(-1,a.dp(48)));
  }
  void refresh(){String title="Vincular esboço";if(note>0)try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT title FROM notes WHERE id=? AND "+Store.ACTIVE,new String[]{""+note})){if(c.moveToFirst()&&token.equals(a.store.setting("advanced.note."+note,""))&&!token.isEmpty())title="Esboço: "+c.getString(0);else{note=0;token="";}}sermon.setText(title);}
  void choose(){ArrayList<Long> ids=new ArrayList<>();ArrayList<String> titles=new ArrayList<>();ids.add(0L);titles.add("Sem esboço vinculado");try(Cursor c=a.store.getReadableDatabase().rawQuery("SELECT id,title FROM notes WHERE "+Store.ACTIVE+" ORDER BY updated DESC",null)){while(c.moveToNext()){ids.add(c.getLong(0));titles.add(c.getString(1));}}new AlertDialog.Builder(a).setTitle("Selecionar pregação").setItems(titles.toArray(new String[0]),(d,i)->{note=ids.get(i);token="";if(note>0){token=a.store.setting("advanced.note."+note,"");if(token.isEmpty()){token=UUID.randomUUID().toString();a.store.settingPut("advanced.note."+note,token);}}refresh();}).setNegativeButton("Cancelar",null).show();}
  void apply(JSONObject o)throws Exception{o.put("time",LocalTime.parse(chosenTime).format(DateTimeFormatter.ofPattern("HH:mm")));o.put("lead",LEADS[Math.max(0,lead.getSelectedItemPosition())]);o.put("note",note);o.put("token",token);}
 }
 static long when(JSONObject j){try{int lead=j.optInt("lead",-1);if(j.optBoolean("done")||lead<0)return -1;return LocalDate.parse(j.getString("date")).atTime(LocalTime.parse(j.getString("time"))).atZone(ZoneId.systemDefault()).minusMinutes(lead).toInstant().toEpochMilli();}catch(Exception e){return -1;}}
 static void cancel(Context c,String key){AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am!=null)am.cancel(StudyReminder.intent(c,key,0));c.getSharedPreferences("seven_reminders",Context.MODE_PRIVATE).edit().remove(key).apply();}
 static void schedule(Context c,String key,JSONObject j){long time=when(j);if(time<=System.currentTimeMillis()){cancel(c,key);return;}AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am==null)return;c.getSharedPreferences("seven_reminders",Context.MODE_PRIVATE).edit().putLong(key,time).apply();am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time,StudyReminder.intent(c,key,time));}
 static void reschedule(Context c,Store store){try{Set<String> live=new HashSet<>();try(Cursor cursor=store.getReadableDatabase().rawQuery("SELECT key,value FROM settings WHERE key LIKE 'plus.agenda.%'",null)){while(cursor.moveToNext()){String key=cursor.getString(0);live.add(key);try{JSONObject j=new JSONObject(cursor.getString(1));if(j.has("lead"))schedule(c,key,j);}catch(Exception ignored){}}}for(String key:c.getSharedPreferences("seven_reminders",Context.MODE_PRIVATE).getAll().keySet())if(!live.contains(key))cancel(c,key);}catch(Exception e){android.util.Log.w("Journey","Não foi possível reagendar",e);}}
}
