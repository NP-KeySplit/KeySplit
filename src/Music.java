import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.BooleanControl;
import java.net.URL;

final class Music {
    private static Clip currentClip;
    private static String currentName = "";
    private static int volume = 30;
    private static boolean muted;
    private static boolean stoppedForMute;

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
            currentClip = nextClip;
            currentName = fileName;
            // 새 곡도 재생 전에 설정을 적용하여 전환 순간 원래 크기로 소리 나는 현상 방지함
            applyVolume();
            if (!stoppedForMute) nextClip.loop(Clip.LOOP_CONTINUOUSLY);
        } catch (Exception e) {
            if (nextClip != null) nextClip.close();
            // 오디오 장치나 파일에 문제가 있어도 게임은 계속 실행함
            System.err.println("음악 재생 실패: " + fileName + " / " + e.getMessage());
        }
    }

    static synchronized int getVolume() {
        return volume;
    }

    static synchronized boolean isMuted() {
        return muted;
    }

    static synchronized void setVolume(int value) {
        volume = Math.max(0, Math.min(100, value));
        applyVolume();
    }

    static synchronized void setMuted(boolean value) {
        muted = value;
        applyVolume();
    }

    private static void applyVolume() {
        if (currentClip == null || !currentClip.isOpen()) return;
        boolean silent = muted || volume == 0;
        boolean hasMute = currentClip.isControlSupported(BooleanControl.Type.MUTE);
        boolean hasGain = currentClip.isControlSupported(FloatControl.Type.MASTER_GAIN);
        boolean hasVolume = currentClip.isControlSupported(FloatControl.Type.VOLUME);
        if (hasMute) {
            BooleanControl control = (BooleanControl) currentClip.getControl(BooleanControl.Type.MUTE);
            control.setValue(silent);
        }
        if (hasGain) {
            FloatControl gain = (FloatControl) currentClip.getControl(FloatControl.Type.MASTER_GAIN);
            // 슬라이더 비율을 데시벨로 바꾸고 오디오 장치가 지원하는 범위 안으로 제한함
            float decibels = volume == 0 ? gain.getMinimum()
                    : (float) (20.0 * Math.log10(volume / 100.0));
            gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), decibels)));
        } else if (hasVolume) {
            FloatControl control = (FloatControl) currentClip.getControl(FloatControl.Type.VOLUME);
            float value = silent ? 0f : volume / 100f;
            control.setValue(Math.max(control.getMinimum(), Math.min(control.getMaximum(), value)));
        }
        // 음소거 제어가 없는 장치에서는 위치를 보존한 채 재생을 멈춰 무음 보장함
        if (!hasMute && silent) {
            currentClip.stop();
            stoppedForMute = true;
        } else if (stoppedForMute) {
            stoppedForMute = false;
            currentClip.loop(Clip.LOOP_CONTINUOUSLY);
        }
    }

    static synchronized void stop() {
        if (currentClip != null) {
            currentClip.stop();
            currentClip.close();
            currentClip = null;
        }
        currentName = "";
        stoppedForMute = false;
    }
}
