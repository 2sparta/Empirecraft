package net.perelom.body;

import java.util.HashMap;
import java.util.Map;

public enum BodyPart {
   HEAD_1(0, BodyPart.BodyGroup.HEAD, "HEAD_1"),
   HEAD_2(1, BodyPart.BodyGroup.HEAD, "HEAD_2"),
   HEAD_3(2, BodyPart.BodyGroup.HEAD, "HEAD_3"),
   HEAD_4(3, BodyPart.BodyGroup.HEAD, "HEAD_4"),
   BODY_1(4, BodyPart.BodyGroup.BODY, "BODY_1"),
   BODY_2(5, BodyPart.BodyGroup.BODY, "BODY_2"),
   BODY_3(6, BodyPart.BodyGroup.BODY, "BODY_3"),
   BODY_4(7, BodyPart.BodyGroup.BODY, "BODY_4"),
   BODY_5(8, BodyPart.BodyGroup.BODY, "BODY_5"),
   BODY_6(9, BodyPart.BodyGroup.BODY, "BODY_6"),
   LEFT_ARM_1(10, BodyPart.BodyGroup.LEFT_ARM, "LEFT_ARM_1"),
   LEFT_ARM_2(11, BodyPart.BodyGroup.LEFT_ARM, "LEFT_ARM_2"),
   LEFT_ARM_3(12, BodyPart.BodyGroup.LEFT_HAND, "LEFT_ARM_3"),
   RIGHT_ARM_1(13, BodyPart.BodyGroup.RIGHT_ARM, "RIGHT_ARM_1"),
   RIGHT_ARM_2(14, BodyPart.BodyGroup.RIGHT_ARM, "RIGHT_ARM_2"),
   RIGHT_ARM_3(15, BodyPart.BodyGroup.RIGHT_HAND, "RIGHT_ARM_3"),
   LEFT_LEG_1(16, BodyPart.BodyGroup.LEFT_LEG, "LEFT_LEG_1"),
   LEFT_LEG_2(17, BodyPart.BodyGroup.LEFT_LEG, "LEFT_LEG_2"),
   LEFT_LEG_3(18, BodyPart.BodyGroup.LEFT_FOOT, "LEFT_LEG_3"),
   RIGHT_LEG_1(19, BodyPart.BodyGroup.RIGHT_LEG, "RIGHT_LEG_1"),
   RIGHT_LEG_2(20, BodyPart.BodyGroup.RIGHT_LEG, "RIGHT_LEG_2"),
   RIGHT_LEG_3(21, BodyPart.BodyGroup.RIGHT_FOOT, "RIGHT_LEG_3");

   private final int slotIndex;
   private final BodyPart.BodyGroup group;
   private final String identifier;
   private static final Map<Integer, BodyPart> BY_SLOT = new HashMap<>();
   private static final Map<String, BodyPart> BY_NAME = new HashMap<>();

   BodyPart(int nullxx, BodyPart.BodyGroup nullxxx, String nullxxxx) {
      this.slotIndex = nullxx;
      this.group = nullxxx;
      this.identifier = nullxxxx;
   }

   public int getSlotIndex() {
      return this.slotIndex;
   }

   public BodyPart.BodyGroup getGroup() {
      return this.group;
   }

   public String getIdentifier() {
      return this.identifier;
   }

   public static BodyPart fromSlotIndex(int var0) {
      return BY_SLOT.get(var0);
   }

   public static BodyPart fromString(String var0) {
      return var0 == null ? null : BY_NAME.get(var0.toUpperCase());
   }

   static {
      for (BodyPart var3 : values()) {
         BY_SLOT.put(var3.slotIndex, var3);
         BY_NAME.put(var3.name().toUpperCase(), var3);
      }
   }

   public enum BodyGroup {
      HEAD,
      BODY,
      LEFT_ARM,
      RIGHT_ARM,
      LEFT_LEG,
      RIGHT_LEG,
      LEFT_HAND,
      RIGHT_HAND,
      LEFT_FOOT,
      RIGHT_FOOT;
   }
}
