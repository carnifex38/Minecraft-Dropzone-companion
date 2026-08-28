package com.dorosz.dropzone.attachment;

import com.dorosz.dropzone.Dropzone;

import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModAttachmentTypes {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Dropzone.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<WorkSiteMarkerData>> WORK_SITE_MARKER =
            ATTACHMENT_TYPES.register("work_site_marker", () -> AttachmentType.builder(() -> (WorkSiteMarkerData) null)
                    .serialize(WorkSiteMarkerData.CODEC)
                    .build());

    private ModAttachmentTypes() {}
}
