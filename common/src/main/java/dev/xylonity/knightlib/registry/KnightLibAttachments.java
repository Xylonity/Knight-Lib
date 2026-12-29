package dev.xylonity.knightlib.registry;

import dev.xylonity.knightlib.KnightLib;
import dev.xylonity.knightlib.api.entity.data.AttachmentSerializer;
import dev.xylonity.knightlib.api.entity.data.AttachmentType;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

import java.util.HashSet;
import java.util.Set;

public class KnightLibAttachments {

    /// Attackable bone hitboxes the server has switched off
    public static final AttachmentType<Set<String>> DISABLED_HITBOXES = AttachmentType.builder(KnightLib.of("disabled_hitboxes"), Set::<String>of, AttachmentSerializer.<Set<String>>of(
            names -> {
                final ListTag list = new ListTag();
                names.forEach(name -> list.add(StringTag.valueOf(name)));
                return list;
            },
            tag -> {
                final Set<String> names = new HashSet<>();
                ((ListTag) tag).forEach(name -> names.add(name.getAsString()));
                return names;
            }

    )).synced().build();

    public static void init() {
        ;;
    }

}
