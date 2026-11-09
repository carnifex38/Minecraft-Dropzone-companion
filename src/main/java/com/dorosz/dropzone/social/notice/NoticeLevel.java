package com.dorosz.dropzone.social.notice;

public enum NoticeLevel {
    SILENT,
    GLANCE,
    BUBBLE,
    BUBBLE_AND_CHAT;

    public boolean isSpoken() {
        return this == BUBBLE || this == BUBBLE_AND_CHAT;
    }

    public NoticeLevel cappedAt(NoticeLevel ceiling) {
        return this.compareTo(ceiling) > 0 ? ceiling : this;
    }
}
