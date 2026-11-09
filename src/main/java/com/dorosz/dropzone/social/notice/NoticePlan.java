package com.dorosz.dropzone.social.notice;

public record NoticePlan(NoticeLevel level, String triggerKey, String detail) {
    public static final NoticePlan SILENT = new NoticePlan(NoticeLevel.SILENT, "", "");

    public NoticePlan withLevel(NoticeLevel newLevel) {
        return new NoticePlan(newLevel, this.triggerKey, this.detail);
    }
}
