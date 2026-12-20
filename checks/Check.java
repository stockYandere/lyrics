package com.lyricsnote.app;
import java.util.*;

public class Check {
    static int tests;
    static void eq(Object a,Object b) {
        if(!a.equals(b)) throw new AssertionError("Expected "+b+", got "+a);
        tests++;
    }
    public static void main(String[] args) {
        String id="Ab0_-123456";
        for(String prefix:new String[]{"youtu.be/","www.youtube.com/watch?v=","music.youtube.com/watch?list=X&v=",
                "youtube.com/shorts/","m.youtube.com/live/","www.youtube.com/embed/"})
            eq(SongQuery.videoId("공유 https://"+prefix+id+"?si=22"),id);
        eq(SongQuery.videoId("https://notyoutube.com/watch?v="+id),"");
        eq(SongQuery.videoId("https://youtu.be/"+id+"b"),"");
        eq(SongQuery.clean("오마이걸 (OH MY GIRL) - 다섯 번째 계절 (SSFWL) [가사/Lyrics]"),"오마이걸 (OH MY GIRL) - 다섯 번째 계절 (SSFWL)");
        eq(SongQuery.clean("아티스트 - 제목 (Official Music Video)"),"아티스트 - 제목");
        eq(SongQuery.clean("[MV] 노래 (노래) | 가사"),"노래 (노래)");
        eq(SongQuery.fromPlayer("노래","가수 - Topic"),"가수 - 노래");
        eq(SongQuery.fromPlayer("가수 - 노래","채널"),"가수 - 노래");
        eq(SongQuery.variants("오마이걸 (OH MY GIRL) - 다섯 번째 계절 (SSFWL)").contains("오마이걸 다섯 번째 계절"),true);
        eq(SongQuery.variants("오마이걸 (OH MY GIRL) - 다섯 번째 계절 (SSFWL)").contains("SSFWL"),true);
        eq(SongQuery.variants("가수 노래"),Arrays.asList("가수 노래","노래"));
        List<Lyrics.Cue> c=Lyrics.parse("[ar:A]\n[00:01.5][00:05.00]가\n[00:02.40]나\n[00:04.034]\n[00:06.007]다",8000);
        eq(c.size(),4);eq(Lyrics.plain(c),"가\n나\n가\n다");eq(c.get(1).end,4034L);
        eq(c.get(3).end,8000L);
        eq(Lyrics.srt(c,Arrays.asList("가","나","가","라"),100),
            "1\r\n00:00:01,600 --> 00:00:02,500\r\n가\r\n\r\n"+
            "2\r\n00:00:02,500 --> 00:00:04,134\r\n나\r\n\r\n"+
            "3\r\n00:00:05,100 --> 00:00:06,107\r\n가\r\n\r\n"+
            "4\r\n00:00:06,107 --> 00:00:08,100\r\n라\r\n\r\n");
        eq(Lyrics.parse("[offset:500]\n[00:12.50]Hello",0).get(0).start,12000L);
        eq(Lyrics.plain(Lyrics.parse("[00:03]two\n[00:01]one\n[00:03]둘",0)),"one\ntwo / 둘");
        eq(Lyrics.parse("no timing",0).isEmpty(),true);
        eq(Lyrics.plain(Lyrics.parse("[00:03]<00:03.10>한<00:04.20>글",0)),"한글");
        eq(Lyrics.nonEmpty("가\n\n나\r\n  "),Arrays.asList("가","나"));
        eq(Lyrics.srt(Lyrics.uniform(Arrays.asList("a"),3500),Arrays.asList("a"),3600000),
            "1\r\n01:00:00,000 --> 01:00:03,500\r\na\r\n\r\n");
        try {Lyrics.srt(c,Arrays.asList("a"),0);throw new AssertionError();}catch(IllegalArgumentException ok){tests++;}
        try {Lyrics.srt(c,Arrays.asList("a","b","c","d"),-3000);throw new AssertionError();}catch(IllegalArgumentException ok){tests++;}
        // Timestamp reader
        eq(Lyrics.displayTime(83450),"01:23.45");
        eq(Lyrics.displayTime(1),"00:00.00");
        eq(Lyrics.displayTime(59999),"00:59.99");
        eq(Lyrics.displayTime(60000),"01:00.00");
        eq(Lyrics.displayTime(6000010),"100:00.01");
        String raw="[00:01.01]첫째\n[00:02.02]둘째";
        Lyrics.Timing original=new Lyrics.Timing(raw,4000,"첫째\n둘째");
        eq(original.synced,true);
        eq(original.modified,false);
        eq(original.embedded,false);
        eq(original.copyText("첫째\n둘째"),"첫째\n둘째");
        Lyrics.Timing edited=new Lyrics.Timing(raw,4000,"수정\n\n둘째");
        eq(edited.modified,true);
        eq(edited.synced,true);
        eq(edited.words,Arrays.asList("수정","둘째"));
        eq(Lyrics.displayTime(edited.cues.get(1).start),"00:02.02");
        eq(edited.copyText("수정\n\n둘째"),"수정\n\n둘째");
        eq(new Lyrics.Timing(raw,0,"수정").synced,false);
        eq(new Lyrics.Timing("",0,"일반 가사").synced,false);
        eq(new Lyrics.Timing("",0,"").synced,false);
        Lyrics.Timing inline=new Lyrics.Timing("",0,"[ar:가수]\n"+raw);
        eq(inline.embedded,true);
        eq(inline.synced,true);
        eq(inline.copyText(raw),"첫째\n둘째");
        eq(new Lyrics.Timing("",0,raw+"\n시간 없는 가사").synced,false);
        eq(Lyrics.srt(edited.cues,edited.words,0).contains("00:00:01,010 --> 00:00:02,020\r\n수정"),true);
        System.out.println(tests+" checks passed");
    }
}
