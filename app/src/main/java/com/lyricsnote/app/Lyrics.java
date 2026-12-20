package com.lyricsnote.app;

import java.util.*;
import java.util.regex.*;

final class Lyrics {
    static String displayTime(long ms) {
        long ticks=Math.max(0,ms)/10;
        return String.format(Locale.ROOT,"%02d:%02d.%02d",ticks/6000,ticks/100%60,ticks%100);
    }

    // Both the reader and SRT exporter must pair the same text with each cue.
    static final class Timing {
        final List<Cue> cues;
        final List<String> words;
        final boolean embedded;
        final boolean synced;
        final boolean modified;

        Timing(String lrc,long duration,String body) {
            List<Cue> inline=body.contains("[")?parse(body,0):Collections.emptyList();
            embedded=!inline.isEmpty() && hasOnlyLrcLines(body);
            cues=embedded?inline:parse(lrc,duration);
            List<String> source=nonEmpty(plain(cues));
            words=embedded?source:nonEmpty(body);
            synced=!cues.isEmpty() && cues.size()==words.size();
            modified=synced && !source.equals(words);
        }

        String copyText(String body) {
            return embedded?plain(cues):body;
        }
    }

    private static final Pattern TAG=Pattern.compile("(?i)\\[(?:ar|al|ti|au|by|offset|re|ve|length|id|tool|la|kana|language|editor):.*\\]");
    private static boolean hasOnlyLrcLines(String body) {
        for(String line:nonEmpty(body.replace("\ufeff",""))) {
            if(!TIME.matcher(line).lookingAt() && !TAG.matcher(line).matches()) return false;
        }
        return true;
    }

    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,4}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern OFFSET = Pattern.compile("(?i)\\[offset:\\s*([+-]?\\d{1,8})\\]");
    static class Cue {
        long start, end;
        String text;
        Cue(long start, long end, String text) {
            this.start=start; this.end=end; this.text=text;
        }
    }

    static List<Cue> parse(String raw, long duration) {
        TreeMap<Long,String> lines=new TreeMap<>();
        Matcher meta=OFFSET.matcher(raw);
        long offset=meta.find() ? Long.parseLong(meta.group(1)) : 0;
        for(String line:raw.replace("\ufeff","").split("\\r?\\n")) {
            Matcher m=TIME.matcher(line);
            List<Long> times=new ArrayList<>();
            int last=0;
            while(m.find() && line.substring(last,m.start()).trim().isEmpty()) {
                String ms=(m.group(3)==null?"":m.group(3))+"000";
                long start=Long.parseLong(m.group(1))*60000+Integer.parseInt(m.group(2))*1000+
                    Integer.parseInt(ms.substring(0,3))-offset;
                times.add(Math.max(0,start));
                last=m.end();
            }
            if(times.isEmpty()) continue;
            String value=line.substring(last).replaceAll("<\\d+:\\d{2}(?:[.:]\\d+)?>","").trim();
            for(long time:times) {
                String prev=lines.get(time);
                if(prev==null || prev.isEmpty()) lines.put(time,value);
                else if(!value.isEmpty() && !prev.equals(value)) lines.put(time,prev+" / "+value);
            }
        }
        List<Cue> cues=new ArrayList<>();
        for(Map.Entry<Long,String> e:lines.entrySet()) {
            if(e.getValue().isEmpty()) continue;
            long start=e.getKey();
            Long next=lines.higherKey(start);
            long end=next!=null ? next : (duration>start ? duration : start+4000);
            cues.add(new Cue(start,end,e.getValue()));
        }
        return cues;
    }

    static String plain(List<Cue> cues) {
        StringBuilder out=new StringBuilder();
        for(Cue c:cues) {
            if(out.length()>0) out.append('\n');
            out.append(c.text);
        }
        return out.toString();
    }

    static List<String> nonEmpty(String body) {
        List<String> result=new ArrayList<>();
        for(String line:body.split("[\\r\\n]+")) if(!line.trim().isEmpty()) result.add(line.trim());
        return result;
    }

    private static String stamp(long ms) {
        return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,ms/60000%60,ms/1000%60,ms%1000);
    }

    static String srt(List<Cue> timing, List<String> words, long shift) {
        if(timing.size()!=words.size()) throw new IllegalArgumentException("줄 수가 다릅니다.");
        StringBuilder out=new StringBuilder();
        int seq=1;
        for(int i=0;i<timing.size();i++) {
            Cue cue=timing.get(i);
            long start=Math.max(0,cue.start+shift), end=cue.end+shift;
            if(end<=start) throw new IllegalArgumentException("첫 자막이 사라집니다. 시작 시간을 조정하세요.");
            out.append(seq++).append("\r\n").append(stamp(start)).append(" --> ")
               .append(stamp(end)).append("\r\n").append(words.get(i)).append("\r\n\r\n");
        }
        return out.toString();
    }

    static List<Cue> uniform(List<String> words, long interval) {
        List<Cue> cues=new ArrayList<>();
        for(int i=0;i<words.size();i++) cues.add(new Cue(i*interval,(i+1)*interval,words.get(i)));
        return cues;
    }
}
