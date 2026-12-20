package com.lyricsnote.app;

import java.util.*;
import java.util.regex.*;

final class SongQuery {
    private static final Pattern VIDEO=Pattern.compile(
        "(?i)https?://(?:(?:www|m|music)\\.)?(?:youtu\\.be/|youtube\\.com/(?:watch\\?(?:[^\\s#]*?&)?v=|(?:shorts|live|embed|v)/))([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])");
    static String videoId(String input) {
        Matcher m=VIDEO.matcher(input);
        return m.find()?m.group(1):"";
    }
    static String clean(String value) {
        return value.replaceAll("(?i)https?://\\S+"," ")
            .replaceAll("(?i)\\[[^\\]]*(?:가사|번역|lyrics?|official|m/?v|audio|4k|hd|한글|자막)[^\\]]*\\]"," ")
            .replaceAll("(?i)\\([^)]*(?:가사|번역|lyrics?|official|m/?v\\b|music video|audio|자막)[^)]*\\)"," ")
            .replaceAll("(?i)(?:[|｜ㅣ/•-]\\s*)?(?:official\\s+)?(?:music video|lyrics?(?: video)?|m/?v|audio|가사(?:\\s*/\\s*lyrics?)?)\\s*$","")
            .replaceAll("[“”‘’\"♪♫]"," ").replaceAll("\\s+"," ").trim();
    }
    static String fromPlayer(String title,String artist) {
        String song=clean(title);
        String by=artist.replaceFirst("(?i) - Topic$","").trim();
        if(by.isEmpty() || song.matches(".*\\s[-–—]\\s.*") ||
            song.toLowerCase(Locale.ROOT).contains(by.toLowerCase(Locale.ROOT))) return song;
        return by+" - "+song;
    }
    static List<String> variants(String input) {
        String clean=input.trim().replaceAll("\\s+"," ");
        String[] parts=clean.split("\\s+[-–—]\\s+",2);
        LinkedHashSet<String> queries=new LinkedHashSet<>();
        queries.add(clean.replaceAll("\\s+[-–—]\\s+"," "));
        String simple=clean.replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]"," ").replaceAll("\\s+[-–—]\\s+"," ").replaceAll("\\s+"," ").trim();
        queries.add(simple);
        if(parts.length==2) {
            queries.add(parts[1].replaceAll("\\([^)]*\\)","").trim());
            Matcher alias=Pattern.compile("\\(([^()]+)\\)").matcher(parts[1]);
            if(alias.find() && !alias.group(1).matches("(?i)feat.*")) queries.add(alias.group(1).trim());
            queries.add(parts[0].replaceAll("\\([^)]*\\)","").trim());
        } else if(simple.contains(" ")) queries.add(simple.substring(simple.indexOf(' ')+1).trim());
        queries.remove("");
        return new ArrayList<>(queries);
    }
}
