import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.net.URL;

final class Music {
    private static Clip currentClip;
    private static String currentName = "";

    private Music() {
    }

    // 모든 화면에서 같은 재생 상태를 사용하여 화면 전환 시 음악 중복 재생 방지함
    static synchronized void play(String fileName) {
        if (currentName.equals(fileName) && currentClip != null && currentClip.isOpen()) return;
        URL resource = Music.class.getResource("/musics/" + fileName);
        if (resource == null) {
            System.err.println("음악 파일을 찾을 수 없음: " + fileName);
            return;
        }
        stop();
        Clip nextClip = null;
        // Clip에 오디오를 불러온 뒤 입력 스트림은 닫고 반복 재생만 유지함
        try (AudioInputStream input = AudioSystem.getAudioInputStream(resource)) {
            nextClip = AudioSystem.getClip();
            nextClip.open(input);
            nextClip.loop(Clip.LOOP_CONTINUOUSLY);
            currentClip = nextClip;
            currentName = fileName;
        } catch (Exception e) {
            if (nextClip != null) nextClip.close();
            // 오디오 장치나 파일에 문제가 있어도 게임은 계속 실행함
            System.err.println("음악 재생 실패: " + fileName + " / " + e.getMessage());
        }
    }

    static synchronized void stop() {
        if (currentClip != null) {
            currentClip.stop();
            currentClip.close();
            currentClip = null;
        }
        currentName = "";
    }
}
