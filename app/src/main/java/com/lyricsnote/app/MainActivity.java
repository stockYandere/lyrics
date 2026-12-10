package com.lyricsnote.app;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final int BG=0xff141519, PANEL=0xff202229, TEXT=0xfff0f1f4, MUTED=0xffa2a8b4, ACCENT=0xffa6c8ff, LINE=0xff33353d;
    private final ArrayList<Note> notes = new ArrayList<>();
    private LinearLayout root, rows;
    private EditText titleInput, lyricsInput, searchInput;
    private TextView saved;
    private Note current;
    private String query="";
    private static class Note {
        String id=UUID.randomUUID().toString(), title="", lyrics="";
        long updated=System.currentTimeMillis();
        Note() {}
        Note(JSONObject j) {id=j.optString("id",id);title=j.optString("title");lyrics=j.optString("lyrics");updated=j.optLong("updated",updated);}
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("title",title).put("lyrics",lyrics).put("updated",updated);}
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); load();
        if(state!=null) {query=state.getString("query", ""); String id=state.getString("note"); for(Note n:notes) if(n.id.equals(id)){showEditor(n,false);return;}}
        showList();
    }
    @Override protected void onSaveInstanceState(Bundle b) {super.onSaveInstanceState(b); b.putString("query",query); if(current!=null)b.putString("note",current.id);}
    private void load(){try{JSONArray a=new JSONArray(getPreferences(MODE_PRIVATE).getString("notes","[]"));for(int i=0;i<a.length();i++)notes.add(new Note(a.getJSONObject(i)));}catch(JSONException e){toast("저장된 메모를 읽지 못했습니다.");}}
    private boolean store(){try{JSONArray a=new JSONArray();for(Note n:notes)a.put(n.json());return getPreferences(MODE_PRIVATE).edit().putString("notes",a.toString()).commit();}catch(JSONException e){return false;}}
    private int dp(float v){return (int)(getResources().getDisplayMetrics().density*v+0.5f);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private TextView button(String label,int color,Runnable action){TextView v=text(label,14,color);v.setGravity(Gravity.CENTER);v.setPadding(dp(12),dp(9),dp(12),dp(9));v.setMinHeight(dp(44));v.setBackground(bg(PANEL,8));v.setOnClickListener(w->action.run());return v;}
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout horizontal(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private void screen(){root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(16),dp(10),dp(16),dp(10));root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();}
    private void space(LinearLayout p,int h){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(LINE);p.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void hideKeyboard(){View f=getCurrentFocus();if(f!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(),0);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private EditText field(String hint,boolean single){EditText v=new EditText(this);v.setTextColor(TEXT);v.setHintTextColor(MUTED);v.setTextSize(16);v.setHint(hint);v.setSingleLine(single);v.setPadding(dp(12),dp(10),dp(12),dp(10));v.setBackground(bg(PANEL,8));v.setInputType(android.text.InputType.TYPE_CLASS_TEXT|(single?0:android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));return v;}
    private void watch(EditText v,Runnable r){v.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){r.run();}public void afterTextChanged(Editable e){}});}
    private void showList(){current=null;screen();LinearLayout head=horizontal();TextView h=text("가사 메모장",23,TEXT);h.setTypeface(null,Typeface.BOLD);head.addView(h,new LinearLayout.LayoutParams(0,dp(46),1));head.addView(button("＋ 새 문서",ACCENT,this::newNote));root.addView(head);space(root,8);searchInput=field("제목 또는 가사 검색",true);searchInput.setText(query);root.addView(searchInput,new LinearLayout.LayoutParams(-1,dp(46)));space(root,8);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);rows=vertical();scroll.addView(rows,new ScrollView.LayoutParams(-1,-1));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));watch(searchInput,()->{query=searchInput.getText().toString();renderNotes();});renderNotes();}
    private void renderNotes(){rows.removeAllViews();ArrayList<Note> sorted=new ArrayList<>(notes);sorted.sort((a,b)->Long.compare(b.updated,a.updated));String q=query.toLowerCase(Locale.ROOT);int count=0;for(Note n:sorted){if(!n.title.toLowerCase(Locale.ROOT).contains(q)&&!n.lyrics.toLowerCase(Locale.ROOT).contains(q))continue;count++;LinearLayout row=vertical();row.setPadding(dp(10),dp(12),dp(10),dp(12));TextView t=text(n.title.trim().isEmpty()?"제목 없음":n.title,17,TEXT);t.setTypeface(null,Typeface.BOLD);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);row.addView(t);String snippet=n.lyrics.replace('\n',' ').replace('\r',' ').trim();TextView sub=text(snippet.isEmpty()?"가사 없음":snippet,13,MUTED);sub.setSingleLine();sub.setEllipsize(TextUtils.TruncateAt.END);row.addView(sub);row.setOnClickListener(v->{hideKeyboard();showEditor(n,false);});row.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle("문서 삭제").setMessage("이 가사 메모를 삭제할까요?").setNegativeButton("취소",null).setPositiveButton("삭제",(d,w)->{notes.remove(n);if(!store()){notes.add(n);toast("삭제하지 못했습니다.");}renderNotes();}).show();return true;});rows.addView(row,new LinearLayout.LayoutParams(-1,-2));divider(rows);}
        TextView empty=text((count==0&&!q.isEmpty()?"검색 결과 없음\n\n":"")+"＋\n빈 공간을 눌러 새 문서 만들기",15,MUTED);empty.setGravity(Gravity.CENTER);empty.setMinHeight(dp(100));empty.setOnClickListener(v->newNote());rows.addView(empty,new LinearLayout.LayoutParams(-1,-2,1));rows.setOnClickListener(v->newNote());}
    private void newNote(){hideKeyboard();Note n=new Note();notes.add(n);if(!store())toast("저장 공간을 확인해 주세요.");query="";showEditor(n,true);}
    private void showEditor(Note n,boolean fresh){current=n;screen();LinearLayout top=horizontal();top.addView(button("‹ 목록",ACCENT,()->{hideKeyboard();showList();}));saved=text("자동 저장",13,MUTED);saved.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);top.addView(saved,new LinearLayout.LayoutParams(0,dp(44),1));root.addView(top);space(root,8);
        titleInput=field("노래 제목 / 가수",true);titleInput.setText(n.title);root.addView(titleInput,new LinearLayout.LayoutParams(-1,dp(50)));space(root,8);
        LinearLayout actions=horizontal();TextView copy=button("전체 복사",ACCENT,this::copyLyrics);TextView paste=button("전체 붙여넣기",ACCENT,this::pasteLyrics);actions.addView(copy,new LinearLayout.LayoutParams(0,dp(44),1));View gap=new View(this);actions.addView(gap,new LinearLayout.LayoutParams(dp(8),1));actions.addView(paste,new LinearLayout.LayoutParams(0,dp(44),1));root.addView(actions);space(root,8);
        lyricsInput=field("가사를 입력하거나 붙여넣으세요.",false);lyricsInput.setGravity(Gravity.TOP|Gravity.LEFT);lyricsInput.setHorizontallyScrolling(false);lyricsInput.setLineSpacing(dp(5),1f);lyricsInput.setText(n.lyrics);root.addView(lyricsInput,new LinearLayout.LayoutParams(-1,0,1));watch(titleInput,this::saveEditor);watch(lyricsInput,this::saveEditor);root.requestFocus();}
    private void saveEditor(){if(current==null)return;current.title=titleInput.getText().toString();current.lyrics=lyricsInput.getText().toString();current.updated=System.currentTimeMillis();saved.setText(store()?"자동 저장됨":"저장 실패");}
    private android.content.ClipboardManager clipboard(){return (android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);}
    private void copyLyrics(){clipboard().setPrimaryClip(ClipData.newPlainText("가사",lyricsInput.getText().toString()));if(android.os.Build.VERSION.SDK_INT<33)toast("가사 전체 복사 완료");}
    private void pasteLyrics(){ClipData data=clipboard().getPrimaryClip();if(data==null||data.getItemCount()==0){toast("복사된 텍스트가 없습니다.");return;}CharSequence s=data.getItemAt(0).getText();if(s==null){toast("클립보드에 텍스트가 없습니다.");return;}lyricsInput.setText(s.toString());lyricsInput.setSelection(0);lyricsInput.clearFocus();hideKeyboard();root.requestFocus();toast("가사 전체 교체 완료");}
    @Override public void onBackPressed(){if(current!=null){hideKeyboard();showList();}else super.onBackPressed();}
}
