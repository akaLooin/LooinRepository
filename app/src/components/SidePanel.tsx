import { useEffect, useRef, useState } from "react";
import { Animated, BackHandler, Easing, PanResponder, Pressable, View } from "react-native";
import { usePortal } from "./Portal";
import { AppText } from "./AppText";
import { X } from "./icons";
import { tokens, useInsets, useTheme } from "../theme";
import { notesWidth } from "../lib/notesDrawer";

/**
 * A panel that slides in from the right over a dimmed screen (메인 앱, user 2026-12-12: the ≡ menu as a list from
 * the right, not a sheet from the bottom). Closes on a tap on the dim side, ✕, Android back, or a swipe to the right.
 */
export function SidePanel({ visible, onClose, title, children }: { visible: boolean; onClose: () => void; title: string; children: React.ReactNode }) {
  const { c } = useTheme();
  const insets = useInsets();
  const width = Math.min(340, Math.round(notesWidth() * 0.84));
  const x = useRef(new Animated.Value(0)).current; // 0 = out of sight, 1 = in
  const [mounted, setMounted] = useState(visible);
  const closing = useRef(onClose);
  closing.current = onClose;
  useEffect(() => {
    if (visible) {
      setMounted(true);
      Animated.timing(x, { toValue: 1, duration: 220, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start();
    } else if (mounted) {
      Animated.timing(x, { toValue: 0, duration: 180, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start(({ finished }) => { if (finished) setMounted(false); });
    }
  }, [visible]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => {
    if (!visible) return;
    const sub = BackHandler.addEventListener("hardwareBackPress", () => { closing.current(); return true; });
    return () => sub.remove();
  }, [visible]);
  const swipe = useRef(PanResponder.create({
    onMoveShouldSetPanResponder: (_, g) => g.dx > 14 && Math.abs(g.dx) > Math.abs(g.dy) * 1.5,
    onPanResponderMove: (_, g) => x.setValue(Math.max(0, Math.min(1, 1 - g.dx / width))),
    onPanResponderRelease: (_, g) => {
      if (g.dx > width * 0.3 || g.vx > 0.5) closing.current();
      else Animated.timing(x, { toValue: 1, duration: 150, useNativeDriver: true }).start();
    },
    onPanResponderTerminate: () => Animated.timing(x, { toValue: 1, duration: 150, useNativeDriver: true }).start(),
  })).current.panHandlers;
  const node = mounted || visible ? (
    <View style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0 }}>
      <Animated.View style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0, backgroundColor: tokens.scrim, opacity: x }}>
        <Pressable style={{ flex: 1 }} onPress={onClose} accessibilityLabel="닫기" />
      </Animated.View>
      <Animated.View {...swipe} accessibilityViewIsModal
        style={{ position: "absolute", right: 0, top: 0, bottom: 0, width, backgroundColor: c.surfaceRaised, paddingTop: insets.top + 8, paddingBottom: insets.bottom + 8,
          borderTopLeftRadius: tokens.radius.lg, borderBottomLeftRadius: tokens.radius.lg,
          transform: [{ translateX: x.interpolate({ inputRange: [0, 1], outputRange: [width, 0] }) }] }}>
        <View style={{ flexDirection: "row", alignItems: "center", height: tokens.layout.headerHeight, paddingHorizontal: tokens.layout.gutter - 4 }}>
          <AppText variant="screenTitle" accessibilityRole="header" style={{ flex: 1 }}>{title}</AppText>
          <Pressable onPress={onClose} hitSlop={10} accessibilityRole="button" accessibilityLabel={`${title} 닫기`}
            style={{ width: 34, height: 34, borderRadius: 17, backgroundColor: c.surface, alignItems: "center", justifyContent: "center" }}>
            <X size={18} color={c.text} />
          </Pressable>
        </View>
        <View style={{ flex: 1, paddingHorizontal: tokens.layout.gutter - 8 }}>{children}</View>
      </Animated.View>
    </View>
  ) : null;
  usePortal(node);
  return null;
}
