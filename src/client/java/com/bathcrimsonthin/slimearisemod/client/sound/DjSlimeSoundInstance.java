package com.bathcrimsonthin.slimearisemod.client.sound;

import com.bathcrimsonthin.slimearisemod.entity.DjSlimeEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

@Environment(EnvType.CLIENT)
public class DjSlimeSoundInstance extends AbstractTickableSoundInstance {

    private static final Map<Integer, DjSlimeSoundInstance> ACTIVE_SOUNDS = new HashMap<>();

    private final DjSlimeEntity slime;
    private final DjSlimeEntity.DjDiscTrack playingTrack;

    public DjSlimeSoundInstance(DjSlimeEntity slime, DjSlimeEntity.DjDiscTrack track) {
        super(track.sound.value(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.slime = slime;
        this.playingTrack = track;
        this.looping = true;
        this.delay = 0;
        this.volume = 1.4F;
        this.pitch = 1.0F;
        this.x = slime.getX();
        this.y = slime.getY();
        this.z = slime.getZ();
    }

    public static void register() {
        DjSlimeEntity.clientMusicTicker = DjSlimeSoundInstance::updateClientMusic;
    }

    public DjSlimeEntity.DjDiscTrack getPlayingTrack() {
        return this.playingTrack;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        // 死亡・消滅・チャンクアンロード・曲変更のいずれかが起きたら即座に音を停止
        if (this.slime.isRemoved()
                || !this.slime.isAlive()
                || this.slime.getCurrentTrack() != this.playingTrack) {
            ACTIVE_SOUNDS.remove(this.slime.getId(), this);
            this.stop();
            return;
        }

        // エンティティの現在位置へ音源をリアルタイム追従
        this.x = this.slime.getX();
        this.y = this.slime.getY();
        this.z = this.slime.getZ();
    }

    public static void updateClientMusic(DjSlimeEntity slime) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || slime.isSilent()) {
            return;
        }

        // 可聴範囲（28ブロック）外なら新規再生しない
        if (mc.player.distanceToSqr(slime) > 784.0D) {
            return;
        }

        DjSlimeEntity.DjDiscTrack currentTrack = slime.getCurrentTrack();
        DjSlimeSoundInstance active = ACTIVE_SOUNDS.get(slime.getId());

        if (active == null || active.isStopped() || active.getPlayingTrack() != currentTrack) {
            if (active != null && !active.isStopped()) {
                mc.getSoundManager().stop(active);
            }
            DjSlimeSoundInstance nextSound = new DjSlimeSoundInstance(slime, currentTrack);
            ACTIVE_SOUNDS.put(slime.getId(), nextSound);
            mc.getSoundManager().play(nextSound);
        }
    }
}