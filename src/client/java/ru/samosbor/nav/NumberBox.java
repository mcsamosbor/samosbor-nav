package ru.samosbor.nav;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Поле ввода, принимающее только числа: цифры, минус и разделитель дробной части.
 * В 26.x у EditBox больше нет setFilter, поэтому вставка фильтруется здесь.
 */
@Environment(EnvType.CLIENT)
final class NumberBox extends EditBox {
   NumberBox(Font font, int x, int y, int w, int h) {
      super(font, x, y, w, h, Component.empty());
   }

   @Override
   public void insertText(String text) {
      if (text.chars().allMatch(NumberBox::allowed)) {
         super.insertText(text);
      }
   }

   private static boolean allowed(int c) {
      return c >= '0' && c <= '9' || c == '-' || c == '−' || c == '.' || c == ',';
   }
}
