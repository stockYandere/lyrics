package com.lyricsnote.app;

import android.app.*;
import android.os.Bundle;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.provider.Settings;
import android.view.inputmethod.EditorInfo;

public class MainActivity extends Activity {
    private static final int BG=0xff141519, PANEL=0xff202229, TEXT=0xfff0f1f4, MUTED=0xffa2a8b4, ACCENT=0xffa6c8ff, LINE=0xff33353d;
    private final ArrayList<Note> notes = new ArrayList<>();
    private LinearLayout root, rows;
    private EditText titleInput, lyricsInput, searchInput;
    private TextView saved;
    private Note current;
    private String query="";
    private static class Note {
        String lrc=""; long duration;
        String id=UUID.randomUUID().toString(), title="", lyrics="";
        long updated=System.currentTimeMillis();
        Note() {}
        Note(JSONObject j) {lrc=j.optString("lrc","");duration=j.optLong("duration",0);id=j.optString("id",id);title=j.optString("title");lyrics=j.optString("lyrics");updated=j.optLong("updated",updated);}
        JSONObject json() throws JSONException {return new JSONObject().put("lrc",lrc).put("duration",duration).put("id",id).put("title",title).put("lyrics",lyrics).put("updated",updated);}
    }

    private static final int SAVE_SRT=20, GRANT_ACCESS=21;
    private final ExecutorService worker=Executors.newFixedThreadPool(2);
    private Future<?> lookup;
    private int generation;
    private EditText online;
    private LinearLayout matches;
    private TextView status;
    private long songLength;
    private String pendingSrt;
    private boolean inCatalog;
    private AlertDialog popup;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        load();
        if(state!=null) {
            query=state.getString("query","");
            pendingSrt=state.getString("pending");
            String id=state.getString("note");
            for(Note n:notes) if(n.id.equals(id)) current=n;
            if(state.containsKey("online")) {
                catalog(state.getString("online",""),state.getLong("length"),state.getBoolean("searching"));
                return;
            }
            if(current!=null) {
                scrollId=current.id;
                firstCue=state.getInt("cue");
                cueInset=state.getInt("inset");
                showEditor(current,state.getBoolean("editing"));
                return;
            }
        }
        showList();
        if(state==null) shared(getIntent());
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        shared(intent);
    }
    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("query",query);
        if(current!=null) {
            rememberScroll();
            b.putString("note",current.id);
            b.putBoolean("editing",!reading);
            b.putInt("cue",firstCue);
            b.putInt("inset",cueInset);
        }
        if(inCatalog) {
            b.putString("online",online.getText().toString());
            b.putBoolean("searching",lookup!=null);
            b.putLong("length",songLength);
        }
        if(pendingSrt!=null && pendingSrt.length()<150000) b.putString("pending",pendingSrt);
    }
    private void cancelLookup() {
        generation++;
        if(lookup!=null) lookup.cancel(true);
        lookup=null;
    }
    @Override protected void onDestroy() {
        cancelLookup();
        worker.shutdownNow();
        if(popup!=null) popup.dismiss();
        super.onDestroy();
    }
    private void load(){try{JSONArray a=new JSONArray(getPreferences(MODE_PRIVATE).getString("notes","[]"));for(int i=0;i<a.length();i++)notes.add(new Note(a.getJSONObject(i)));}catch(JSONException e){toast("저장된 메모를 읽지 못했습니다.");}}
    private boolean store(){try{JSONArray a=new JSONArray();for(Note n:notes)a.put(n.json());return getPreferences(MODE_PRIVATE).edit().putString("notes",a.toString()).commit();}catch(JSONException e){return false;}}
    private int dp(float v){return (int)(getResources().getDisplayMetrics().density*v+0.5f);}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private TextView button(String label,int color,Runnable action){TextView v=text(label,14,color);v.setGravity(Gravity.CENTER);v.setPadding(dp(9),dp(9),dp(9),dp(9));v.setMinHeight(dp(44));v.setBackground(bg(PANEL,8));v.setOnClickListener(w->action.run());return v;}
    private LinearLayout vertical(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout horizontal(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.HORIZONTAL);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private void screen(){reading=false;timedList=null;cancelLookup();inCatalog=false;root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(16),dp(10),dp(16),dp(10));root.setFocusableInTouchMode(true);setContentView(root);root.requestFocus();}
    private void space(LinearLayout p,int h){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(LINE);p.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
    private void hideKeyboard(){View f=getCurrentFocus();if(f!=null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(),0);}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private EditText field(String hint,boolean single){EditText v=new EditText(this);v.setTextColor(TEXT);v.setHintTextColor(MUTED);v.setTextSize(16);v.setHint(hint);v.setSingleLine(single);v.setPadding(dp(12),dp(10),dp(12),dp(10));v.setBackground(bg(PANEL,8));v.setInputType(android.text.InputType.TYPE_CLASS_TEXT|(single?0:android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));return v;}
    private void watch(EditText v,Runnable r){v.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){r.run();}public void afterTextChanged(Editable e){}});}
    private void showList(){scrollId="";current=null;screen();LinearLayout head=horizontal();TextView h=text(getApplicationInfo().loadLabel(getPackageManager()).toString(),23,TEXT);h.setTypeface(null,Typeface.BOLD);head.addView(h,new LinearLayout.LayoutParams(0,dp(46),1));head.addView(button("＋ 새 문서",ACCENT,this::newNote));root.addView(head);space(root,8);LinearLayout tools=horizontal();
        equal(tools,button("가사 찾기",ACCENT,()->catalog("",0,false)));
        equal(tools,button("현재 곡",0xff83ead0,()->playback(true)));
        root.addView(tools);space(root,8);
        searchInput=field("저장한 제목 또는 가사 검색",true);searchInput.setText(query);root.addView(searchInput,new LinearLayout.LayoutParams(-1,dp(46)));space(root,8);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);rows=vertical();scroll.addView(rows,new ScrollView.LayoutParams(-1,-1));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));watch(searchInput,()->{query=searchInput.getText().toString();renderNotes();});renderNotes();}
    private void renderNotes(){rows.removeAllViews();ArrayList<Note> sorted=new ArrayList<>(notes);Collections.sort(sorted,(a,b)->Long.compare(b.updated,a.updated));String q=query.toLowerCase(Locale.ROOT);int count=0;for(Note n:sorted){if(!n.title.toLowerCase(Locale.ROOT).contains(q)&&!n.lyrics.toLowerCase(Locale.ROOT).contains(q))continue;count++;LinearLayout row=vertical();row.setPadding(dp(10),dp(12),dp(10),dp(12));TextView t=text(n.title.trim().isEmpty()?"제목 없음":n.title,17,TEXT);t.setTypeface(null,Typeface.BOLD);t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);row.addView(t);String snippet=n.lyrics.replace('\n',' ').replace('\r',' ').trim();TextView sub=text(snippet.isEmpty()?"가사 없음":snippet,13,MUTED);sub.setSingleLine();sub.setEllipsize(TextUtils.TruncateAt.END);row.addView(sub);row.setOnClickListener(v->{hideKeyboard();showEditor(n,false);});row.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle("문서 삭제").setMessage("이 가사 메모를 삭제할까요?").setNegativeButton("취소",null).setPositiveButton("삭제",(d,w)->{notes.remove(n);if(!store()){notes.add(n);toast("삭제하지 못했습니다.");}renderNotes();}).show();return true;});rows.addView(row,new LinearLayout.LayoutParams(-1,-2));divider(rows);}
        TextView empty=text((count==0&&!q.isEmpty()?"검색 결과 없음\n\n":"")+"＋\n빈 공간을 눌러 새 문서 만들기",15,MUTED);empty.setGravity(Gravity.CENTER);empty.setMinHeight(dp(100));empty.setOnClickListener(v->newNote());rows.addView(empty,new LinearLayout.LayoutParams(-1,-2,1));rows.setOnClickListener(v->newNote());}
    private void newNote(){hideKeyboard();Note n=new Note();notes.add(n);if(!store())toast("저장 공간을 확인해 주세요.");query="";showEditor(n,true);}
    private boolean reading;
    private ListView timedList;
    private String scrollId="";
    private int firstCue, cueInset;

    private Lyrics.Timing timing() {
        return new Lyrics.Timing(current.lrc,current.duration,current.lyrics);
    }

    private void rememberScroll() {
        if(!reading || timedList==null || timedList.getChildCount()==0) return;
        firstCue=timedList.getFirstVisiblePosition();
        cueInset=timedList.getChildAt(0).getTop();
    }

    private void showEditor(Note n,boolean fresh) {
        if(!scrollId.equals(n.id)) {
            scrollId=n.id;
            firstCue=cueInset=0;
        }
        current=n;
        Lyrics.Timing t=timing();
        if(!fresh && t.synced) showTimes(n,t);
        else edit(n,t);
    }

    private void showTimes(Note n,Lyrics.Timing t) {
        hideKeyboard();
        screen();
        reading=true;
        LinearLayout tools=horizontal();
        tools.addView(button("‹ 목록",ACCENT,this::showList));
        tools.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        tools.addView(button("전체 복사",ACCENT,this::copyLyrics));
        tools.addView(new View(this),new LinearLayout.LayoutParams(dp(6),1));
        tools.addView(button("SRT 저장",0xff83ead0,this::exportDialog));
        tools.addView(new View(this),new LinearLayout.LayoutParams(dp(6),1));
        TextView edit=button("편집",BG,()->{
            rememberScroll();
            edit(n,t);
        });
        edit.setBackground(bg(ACCENT,8));
        edit.setTypeface(null,Typeface.BOLD);
        edit.setMinWidth(dp(54));
        tools.addView(edit);
        root.addView(tools);
        space(root,15);
        TextView heading=text(n.title.trim().isEmpty()?"제목 없음":n.title,20,TEXT);
        heading.setTypeface(null,Typeface.BOLD);
        heading.setMaxLines(2);
        heading.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(heading);
        space(root,6);
        TextView sub=text("시작 시간  ·  "+t.words.size()+"줄"+(t.modified?"  ·  수정한 가사 순서로 표시":""),13,MUTED);
        root.addView(sub);
        space(root,12);
        divider(root);
        timedList=new ListView(this);
        timedList.setDivider(new android.graphics.drawable.ColorDrawable(LINE));
        timedList.setDividerHeight(dp(1));
        timedList.setVerticalScrollBarEnabled(true);
        timedList.setAdapter(new BaseAdapter() {
            public int getCount(){return t.words.size();}
            public Object getItem(int i){return t.words.get(i);}
            public long getItemId(int i){return i;}
            public boolean areAllItemsEnabled(){return false;}
            public boolean isEnabled(int i){return false;}
            public View getView(int i,View reuse,ViewGroup parent) {
                LinearLayout row=(LinearLayout)reuse;
                if(row==null) {
                    row=horizontal();
                    row.setGravity(Gravity.TOP);
                    row.setPadding(0,dp(12),dp(3),dp(12));
                    TextView clock=text("",14,0xff83ead0);
                    clock.setTypeface(Typeface.MONOSPACE);
                    clock.setSingleLine();
                    clock.setPadding(0,0,dp(15),0);
                    clock.setMinWidth((int)Math.ceil(clock.getPaint().measureText(
                        Lyrics.displayTime(t.cues.get(t.cues.size()-1).start)))+dp(15));
                    row.addView(clock,new LinearLayout.LayoutParams(-2,-2));
                    TextView words=text("",16,TEXT);
                    words.setLineSpacing(dp(3),1);
                    words.setGravity(Gravity.TOP|Gravity.START);
                    row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
                }
                ((TextView)row.getChildAt(0)).setText(Lyrics.displayTime(t.cues.get(i).start));
                ((TextView)row.getChildAt(1)).setText(t.words.get(i));
                return row;
            }
        });
        root.addView(timedList,new LinearLayout.LayoutParams(-1,0,1));
        if(firstCue>0 || cueInset!=0)
            timedList.setSelectionFromTop(Math.min(firstCue,t.words.size()-1),cueInset);
    }

    private void finishEdit() {
        hideKeyboard();
        Lyrics.Timing t=timing();
        if(t.synced) showTimes(current,t);
        else if(!t.cues.isEmpty())
            toast("가사 "+t.words.size()+"줄과 시간 "+t.cues.size()+"개가 맞지 않아요. 빈 줄은 세지 않아요.");
        else toast("표시할 시간 정보가 없어요.");
    }

    private void edit(Note n,Lyrics.Timing t) {
        current=n;
        screen();
        LinearLayout top=horizontal();
        top.addView(button("‹ 목록",ACCENT,()->{hideKeyboard();showList();}));
        top.addView(button("가사 찾기",ACCENT,()->catalog(n.title,0,!n.title.trim().isEmpty())));
        top.addView(button("SRT 저장",0xff83ead0,this::exportDialog));
        saved=text("자동 저장",12,MUTED);
        saved.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        top.addView(saved,new LinearLayout.LayoutParams(0,dp(44),1));
        done=button("완료",BG,this::finishEdit);
        done.setBackground(bg(ACCENT,8));
        done.setMinWidth(dp(52));
        done.setVisibility(!t.cues.isEmpty()?View.VISIBLE:View.GONE);
        top.addView(done);
        root.addView(top);
        space(root,8);
        titleInput=field("노래 제목 / 가수",true);
        titleInput.setText(n.title);
        root.addView(titleInput,new LinearLayout.LayoutParams(-1,dp(50)));
        space(root,8);
        LinearLayout actions=horizontal();
        equal(actions,button("전체 복사",ACCENT,this::copyLyrics));
        equal(actions,button("전체 붙여넣기",ACCENT,this::pasteLyrics));
        root.addView(actions);
        space(root,8);
        if(!t.synced && !t.cues.isEmpty()) {
            TextView warning=text("가사와 시간 개수가 달라요. 줄 수를 맞춘 뒤 완료를 눌러 주세요.",13,0xffffcd88);
            root.addView(warning);
            space(root,8);
        }
        lyricsInput=field("가사를 입력하거나 붙여넣으세요.",false);
        lyricsInput.setGravity(Gravity.TOP|Gravity.START);
        lyricsInput.setHorizontallyScrolling(false);
        lyricsInput.setLineSpacing(dp(5),1f);
        lyricsInput.setText(n.lyrics);
        root.addView(lyricsInput,new LinearLayout.LayoutParams(-1,0,1));
        watch(titleInput,this::saveEditor);
        watch(lyricsInput,this::saveEditor);
        root.requestFocus();
    }

    private TextView done;
    private void saveEditor() {
        if(current==null || reading || inCatalog) return;
        current.title=titleInput.getText().toString();
        current.lyrics=lyricsInput.getText().toString();
        if(current.lrc.isEmpty()) {
            boolean timed=current.lyrics.contains("[") && timing().synced;
            done.setVisibility(timed?View.VISIBLE:View.GONE);
        }
        current.updated=System.currentTimeMillis();
        saved.setText(store()?"저장됨":"저장 실패");
    }
    private android.content.ClipboardManager clipboard(){return (android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);}
    private void copyLyrics(){clipboard().setPrimaryClip(ClipData.newPlainText("가사",timing().copyText(current.lyrics)));if(android.os.Build.VERSION.SDK_INT<33)toast("가사 전체 복사 완료");}
    private void pasteLyrics(){ClipData data=clipboard().getPrimaryClip();if(data==null||data.getItemCount()==0){toast("복사된 텍스트가 없습니다.");return;}CharSequence s=data.getItemAt(0).getText();if(s==null){toast("클립보드에 텍스트가 없습니다.");return;}lyricsInput.setText(s.toString());lyricsInput.setSelection(0);lyricsInput.clearFocus();hideKeyboard();root.requestFocus();toast("가사 전체 교체 완료");}
    private void equal(LinearLayout bar,View view) {
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,dp(46),1);
        if(bar.getChildCount()>0) params.leftMargin=dp(8);
        bar.addView(view,params);
    }
    private void shared(Intent intent) {
        if(!Intent.ACTION_SEND.equals(intent.getAction())) return;
        CharSequence content=intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
        if(content==null) return;
        String raw=content.subSequence(0,Math.min(content.length(),2048)).toString().trim();
        String id=SongQuery.videoId(raw);
        if(popup!=null) popup.dismiss();
        if(!id.isEmpty()) {
            catalog("https://youtu.be/"+id,0,true);
        } else {
            String term=SongQuery.clean(raw);
            boolean shortTitle=raw.length()<150 && !raw.contains("\n") && !raw.contains("://");
            catalog(shortTitle?term:"",0,false);
            status.setText("유튜브 링크를 찾지 못했어요. 곡명을 입력하고 검색하세요.");
        }
    }
    private void returnFromSearch() {
        hideKeyboard();
        if(current!=null) showEditor(current,false);
        else showList();
    }
    private void catalog(String initial,long length,boolean auto) {
        hideKeyboard();
        screen();
        inCatalog=true;
        songLength=length;
        LinearLayout header=horizontal();
        header.addView(button("‹ 뒤로",ACCENT,this::returnFromSearch));
        TextView heading=text("가사 찾기",19,TEXT);
        heading.setGravity(Gravity.CENTER);
        heading.setTypeface(null,Typeface.BOLD);
        header.addView(heading,new LinearLayout.LayoutParams(0,dp(46),1));
        header.addView(button("현재 곡",0xff83ead0,()->playback(true)));
        root.addView(header);
        space(root,10);
        LinearLayout line=horizontal();
        online=field("곡명, 가수 또는 유튜브 링크",true);
        online.setFilters(new InputFilter[]{new InputFilter.LengthFilter(512)});
        online.setText(initial);
        online.setSelectAllOnFocus(true);
        online.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        online.setOnEditorActionListener((v,action,event)->{
            if(action==EditorInfo.IME_ACTION_SEARCH || (event!=null && event.getKeyCode()==KeyEvent.KEYCODE_ENTER && event.getAction()==KeyEvent.ACTION_DOWN)) {
                search(); return true;
            }
            return false;
        });
        line.addView(online,new LinearLayout.LayoutParams(0,dp(48),1));
        line.addView(button("검색",ACCENT,this::search));
        root.addView(line);
        status=text("LRCLIB에서 검색해요. 곡을 누르면 새 메모로 저장돼요.",13,MUTED);
        status.setPadding(dp(4),dp(12),dp(4),dp(12));
        root.addView(status);
        ScrollView list=new ScrollView(this);
        matches=vertical();
        list.addView(matches);
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        watch(online,()->{
            if(updatingQuery) return;
            cancelLookup();
            songLength=0;
            matches.removeAllViews();
            status.setText("곡명과 가수로 검색하거나 유튜브 링크를 붙여넣으세요.");
        });
        if(auto) search();
        else {
            online.requestFocus();
            online.post(()->{if(inCatalog && online.hasFocus())
                ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(online,InputMethodManager.SHOW_IMPLICIT);});
        }
    }
    private void search() {
        String raw=online.getText().toString().trim();
        if(raw.isEmpty()) {toast("곡명이나 가수를 입력하세요.");return;}
        hideKeyboard();
        root.requestFocus();
        cancelLookup();
        final int token=generation;
        final long length=songLength;
        String video=SongQuery.videoId(raw);
        matches.removeAllViews();
        if(video.isEmpty() && raw.contains("://")) {
            status.setText("유튜브 영상 링크를 확인하거나 곡명을 입력하세요.");return;
        }
        status.setText(video.isEmpty()?"LRCLIB에서 가사 찾는 중…":"유튜브에서 영상 제목 확인 중…");
        lookup=worker.submit(()->{
            String term=raw;
            if(!video.isEmpty()) {
                try { term=Catalog.videoTitle(video); } catch(Exception ignored) { term=""; }
                if(term.isEmpty()) {
                    message(token,"영상 제목을 가져오지 못했어요. 곡명으로 검색하세요.");return;
                }
            }
            final String resolved=term;
            if(!video.isEmpty()) runOnUiThread(()->{
                if(token!=generation)return;
                updatingQuery=true;
                online.setText(resolved);
                updatingQuery=false;
                status.setText("LRCLIB에서 가사 찾는 중…");
            });
            try {
                Catalog.Results results=Catalog.search(resolved,length);
                runOnUiThread(()->{if(token==generation)showMatches(results);});
            } catch(Exception e) {
                message(token,"잠시 후 다시 검색하세요.".equals(e.getMessage())?e.getMessage():
                    "가사를 가져오지 못했어요. 인터넷 연결을 확인하고 다시 검색하세요.");
            }
        });
    }
    private boolean updatingQuery;
    private void message(int token,String msg) {
        runOnUiThread(()->{if(token==generation)status.setText(msg);});
    }
    private void showMatches(Catalog.Results result) {
        if(result.songs.isEmpty()) {
            status.setText("가사를 찾지 못했어요. 원제나 영문 제목으로 다시 검색해 보세요.");
            return;
        }
        status.setText("‘"+result.used+"’ · "+result.songs.size()+"곡   누르면 새 메모에 저장");
        for(Catalog.Song s:result.songs) {
            LinearLayout row=vertical();
            row.setPadding(dp(5),dp(12),dp(5),dp(12));
            LinearLayout first=horizontal();
            TextView title=text(s.title,17,TEXT);
            title.setTypeface(null,Typeface.BOLD);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            first.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            first.addView(text(s.synced?"  SRT 가능":"  일반 가사",12,s.synced?0xff83ead0:MUTED));
            row.addView(first);
            String time=s.duration>0?String.format(Locale.ROOT,"  ·  %d:%02d",s.duration/60000,s.duration/1000%60):"";
            TextView detail=text(s.artist+time+(s.album.isEmpty()?"":"  ·  "+s.album),13,ACCENT);
            detail.setSingleLine(); detail.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(detail);
            TextView sample=text(s.lyrics.split("\n",2)[0],13,MUTED);
            sample.setSingleLine();sample.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(sample);
            row.setOnClickListener(v->importSong(s));
            matches.addView(row);
            divider(matches);
        }
    }
    private void importSong(Catalog.Song song) {
        for(Note note:notes) {
            if(note.title.equalsIgnoreCase(song.name())) {
                popup=new AlertDialog.Builder(this).setTitle("이미 저장한 곡이에요")
                    .setMessage(song.name()).setNegativeButton("취소",null)
                    .setNeutralButton("새로 저장",(d,w)->saveSong(song))
                    .setPositiveButton("기존 열기",(d,w)->showEditor(note,false)).show();
                return;
            }
        }
        saveSong(song);
    }
    private void saveSong(Catalog.Song song) {
        Note n=new Note();
        n.title=song.name(); n.lyrics=song.lyrics; n.lrc=song.lrc; n.duration=song.duration;
        notes.add(n);
        if(!store()) {notes.remove(n);toast("저장 공간을 확인하세요.");return;}
        query="";
        showEditor(n,false);
        toast(song.synced?"가사와 자막 시간 저장 완료":"일반 가사 저장 완료");
    }
    private void playback(boolean explain) {
        hideKeyboard();
        try {
            List<Playback> songs=Playback.current(this);
            if(songs.isEmpty()) {toast("곡 정보를 찾지 못했어요. 음악을 재생하거나 유튜브에서 공유하세요.");return;}
            if(songs.size()==1 && songs.get(0).playing) {
                playSearch(songs.get(0));return;
            }
            String[] items=new String[songs.size()];
            for(int i=0;i<items.length;i++) items[i]=songs.get(i).query;
            popup=new AlertDialog.Builder(this).setTitle(songs.get(0).playing?"재생 중인 곡":"일시정지한 곡")
                .setItems(items,(d,w)->playSearch(songs.get(w))).setNegativeButton("취소",null).show();
        } catch(SecurityException e) {
            if(!explain) {toast("알림 접근을 허용한 뒤 현재 곡을 눌러 주세요.");return;}
            popup=new AlertDialog.Builder(this).setTitle("현재 곡 찾기")
                .setMessage("Android에서 재생곡을 확인하려면 알림 접근을 허용해야 해요. 이 권한은 다른 알림에도 접근할 수 있어요. 이 앱은 알림 내용을 저장하지 않고, 현재 곡을 누를 때만 재생 정보를 읽어 제목과 가수로 LRCLIB을 검색해요.\n\n유튜브 공유와 직접 검색은 권한 없이 쓸 수 있어요.")
                .setNegativeButton("취소",null).setPositiveButton("설정 열기",(d,w)->{
                    try {startActivityForResult(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),GRANT_ACCESS);}
                    catch(ActivityNotFoundException ex){toast("휴대폰 설정에서 알림 접근을 검색하세요.");}
                }).show();
        } catch(RuntimeException e) {toast("현재 곡 정보를 읽지 못했어요.");}
    }
    private void playSearch(Playback song) { catalog(song.query,song.length,true); }
    private EditText seconds(LinearLayout panel,String label,String initial,boolean signed) {
        space(panel,10);
        panel.addView(text(label,14,ACCENT));
        EditText input=field("",true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL|
            (signed?InputType.TYPE_NUMBER_FLAG_SIGNED:0));
        input.setText(initial);
        input.setSelectAllOnFocus(true);
        panel.addView(input);
        return input;
    }
    private long milliseconds(EditText field) {
        double sec=Double.parseDouble(field.getText().toString().trim().replace(',','.'));
        if(Double.isNaN(sec) || Math.abs(sec)>86400) throw new NumberFormatException();
        return Math.round(sec*1000);
    }
    private void exportDialog() {
        hideKeyboard();
        Lyrics.Timing model=timing();
        List<Lyrics.Cue> cues=model.cues;
        List<String> words=model.words;
        if(words.isEmpty()) {toast("내보낼 가사가 없어요.");return;}
        boolean synced=model.synced;
        boolean modified=model.modified;
        String description=synced?"원본 시작 시간과 현재 가사 "+words.size()+"줄을 순서대로 연결해요."+
            (modified?"\n수정한 줄 순서가 맞는지 확인하세요.":""):
            (cues.isEmpty()?"시간 정보가 없는 가사예요.":"가사 줄 수가 바뀌어 원본 시간을 적용할 수 없어요.")+
            "\n아래 간격으로 임시 자막을 만들어요. 실제 노래와 맞추려면 시간을 편집해야 해요.";
        LinearLayout panel=vertical();
        panel.setPadding(dp(22),dp(10),dp(22),0);
        panel.addView(text(description,15,TEXT));
        EditText shift=seconds(panel,synced?"전체 시간 이동 (초)  ·  +는 늦게, −는 일찍":"첫 자막 시작 (초)","0",synced);
        EditText step=synced?null:seconds(panel,"한 줄 길이 (초)","3",false);
        ScrollView wrap=new ScrollView(this);
        wrap.addView(panel);
        AlertDialog dialog=new AlertDialog.Builder(this)
            .setTitle(synced?"SRT 저장":"임시 SRT 저장")
            .setView(wrap).setPositiveButton("저장 위치 선택",null).setNegativeButton("취소",null).create();
        popup=dialog;
        dialog.show();
        final List<Lyrics.Cue> timing=cues;
        final List<String> lines=words;
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                long offset=milliseconds(shift);
                long period=synced?0:milliseconds(step);
                if(!synced && (offset<0 || period<100)) {toast("시작은 0초 이상, 한 줄은 0.1초 이상으로 입력하세요.");return;}
                pendingSrt=Lyrics.srt(synced?timing:Lyrics.uniform(lines,period),lines,offset);
                String title=current.title.trim().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_");
                if(title.isEmpty()) title="가사";
                if(title.length()>55) title=title.substring(0,55);
                Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/x-subrip").putExtra(Intent.EXTRA_TITLE,title+(synced?"":"_임시")+".srt");
                startActivityForResult(save,SAVE_SRT);
                dialog.dismiss();
            } catch(NumberFormatException e) {toast("초 단위 숫자를 확인하세요.");}
            catch(IllegalArgumentException e) {toast(e.getMessage());}
            catch(ActivityNotFoundException e) {pendingSrt=null;toast("저장 위치를 선택할 앱을 찾지 못했어요.");}
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==GRANT_ACCESS) { playback(false);return; }
        if(request!=SAVE_SRT) return;
        String body=pendingSrt;
        pendingSrt=null;
        if(result!=RESULT_OK || data==null || data.getData()==null) return;
        if(body==null) {toast("메모에서 SRT 저장을 다시 눌러 주세요.");return;}
        android.net.Uri uri=data.getData();
        Context app=getApplicationContext();
        new Thread(()->{
            boolean ok=false;
            try(OutputStream stream=app.getContentResolver().openOutputStream(uri,"wt")) {
                if(stream==null) throw new IOException();
                stream.write(body.getBytes(StandardCharsets.UTF_8));
                stream.flush();
                ok=true;
            } catch(IOException|RuntimeException e) {ok=false;}
            final String msg=ok?"SRT 저장 완료":"저장에 실패했어요. 다른 폴더를 선택하세요.";
            runOnUiThread(()->Toast.makeText(app,msg,Toast.LENGTH_SHORT).show());
        },"export-srt").start();
    }
    @Override public void onBackPressed() {
        if(inCatalog) returnFromSearch();
        else if(current!=null && !reading && timing().synced) finishEdit();
        else if(current!=null) {hideKeyboard();showList();}
        else super.onBackPressed();
    }
}
