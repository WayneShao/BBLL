package com.xx.blbl.playback;

/**
 * Pure state machine for temporary hold-to-speed playback.
 *
 * <p>Holding OK on a TV remote or holding one finger on the RayNeo right temple
 * touchpad temporarily accelerates VOD playback (2.0x, or 3.0x when already at
 * 2.0x+) and restores the exact prior speed on release, cancel, focus loss, or
 * episode switch.</p>
 */
public final class TempSpeedController {

    public static final float DEFAULT_TEMP_SPEED = 2.0f;
    public static final float BOOSTED_TEMP_SPEED = 3.0f;

    private boolean active;
    private float savedSpeed = 1.0f;
    private float appliedSpeed = 1.0f;

    /**
     * Engages temporary acceleration from {@code currentSpeed}.
     *
     * @return the temporary speed to apply, or {@code -1f} if already active
     */
    public float engage(float currentSpeed) {
        if (active) {
            return -1f;
        }
        float normalized = (Float.isNaN(currentSpeed) || Float.isInfinite(currentSpeed) || currentSpeed <= 0f)
                ? 1.0f : currentSpeed;
        savedSpeed = normalized;
        appliedSpeed = normalized < DEFAULT_TEMP_SPEED ? DEFAULT_TEMP_SPEED : BOOSTED_TEMP_SPEED;
        active = true;
        return appliedSpeed;
    }

    /**
     * Releases temporary acceleration and returns the speed to restore.
     *
     * @return the saved base speed, or {@code -1f} if not currently active
     */
    public float release() {
        if (!active) {
            return -1f;
        }
        active = false;
        float restore = savedSpeed;
        appliedSpeed = restore;
        return restore;
    }

    public boolean isActive() {
        return active;
    }

    public float activeSpeed() {
        return appliedSpeed;
    }

    public float savedSpeed() {
        return savedSpeed;
    }

    public void reset() {
        active = false;
        savedSpeed = 1.0f;
        appliedSpeed = 1.0f;
    }
}
