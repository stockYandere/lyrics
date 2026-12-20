set -eu
mkdir -p out/check
javac -encoding UTF-8 -d out/check app/src/main/java/com/lyricsnote/app/{SongQuery,Lyrics}.java checks/Check.java
java -cp out/check com.lyricsnote.app.Check
