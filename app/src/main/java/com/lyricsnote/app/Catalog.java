package com.lyricsnote.app;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

final class Catalog {
    static class Song {
        String title, artist, album, lyrics, lrc;
        long duration;
        boolean synced;
        Song(JSONObject o) {
            title=read(o,"trackName");
            artist=read(o,"artistName");
            album=read(o,"albumName");
            duration=Math.max(0,Math.round(o.optDouble("duration",0)*1000));
            lrc=read(o,"syncedLyrics");
            List<Lyrics.Cue> cues=Lyrics.parse(lrc,duration);
            synced=!cues.isEmpty();
            lyrics=synced ? Lyrics.plain(cues) : read(o,"plainLyrics");
            if(!synced) lrc="";
        }
        String name() {return artist.isEmpty()?title:artist+" - "+title;}
    }
    static class Results {
        String used="";
        final List<Song> songs=new ArrayList<>();
    }
    private static String read(JSONObject o,String key) {return o.isNull(key)?"":o.optString(key,"").trim();}
    private static String encode(String s) throws IOException {return URLEncoder.encode(s,"UTF-8");}
    private static String get(String url) throws IOException {
        if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(6500);
        c.setReadTimeout(9500);
        c.setRequestProperty("User-Agent","LyricsNote/1.2.0 (https://github.com/stockYandere/lyrics)");
        c.setRequestProperty("Accept","application/json");
        try {
            int code=c.getResponseCode();
            if(code==429) throw new IOException("잠시 후 다시 검색하세요.");
            if(code!=200) throw new IOException("HTTP "+code);
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buf=new byte[8192];
                for(int n;(n=in.read(buf))!=-1;) {
                    if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                    if(out.size()+n>4000000) throw new IOException("응답 크기 초과");
                    out.write(buf,0,n);
                }
                return new String(out.toByteArray(),StandardCharsets.UTF_8);
            }
        } finally { c.disconnect(); }
    }
    static String videoTitle(String id) throws IOException, JSONException {
        if(!id.matches("[a-zA-Z0-9_-]{11}")) throw new IOException();
        JSONObject data=new JSONObject(get("https://www.youtube.com/oembed?format=json&url="+
            encode("https://www.youtube.com/watch?v="+id)));
        String title=SongQuery.clean(read(data,"title"));
        String author=read(data,"author_name");
        if(author.endsWith(" - Topic")) title=SongQuery.fromPlayer(title,author);
        return title;
    }
    static Results search(String term,long length) throws IOException,JSONException {
        Results result=new Results();
        for(String query:SongQuery.variants(term)) {
            result.used=query;
            JSONArray records=new JSONArray(get("https://lrclib.net/api/search?q="+encode(query)));
            for(int i=0;i<records.length();i++) {
                JSONObject record=records.optJSONObject(i);
                if(record==null || record.optBoolean("instrumental",false)) continue;
                Song song=new Song(record);
                if(!song.lyrics.isEmpty() && !song.title.isEmpty()) result.songs.add(song);
            }
            if(!result.songs.isEmpty()) break;
        }
        Collections.sort(result.songs,(a,b)->Integer.compare(score(b,term,length),score(a,term,length)));
        return result;
    }
    private static int score(Song s,String term,long length) {
        String q=term.toLowerCase(Locale.ROOT);
        int points=s.synced?4:0;
        if(q.contains(s.title.toLowerCase(Locale.ROOT))) points+=10;
        if(!s.artist.isEmpty() && q.contains(s.artist.toLowerCase(Locale.ROOT))) points+=8;
        if(length>0 && Math.abs(s.duration-length)<3000) points+=6;
        return points;
    }
}
