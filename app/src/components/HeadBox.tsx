import type { ReactNode } from "react";
import { View, type StyleProp, type ViewProps, type ViewStyle } from "react-native";

/**
 * A box whose left end is painted in a second colour (an event's calendar colour, user 2026-12-08). The end is the
 * box's own left part, as wide as its corner curve, drawn as a piece with the box's own left corners, so it always
 * fits the box's outline; a thin line clipped by the corners used to shrink into a crescent at the top and bottom.
 * `outer` styles the whole box (size, margins), `style` the coloured body that holds the content (padding, layout).
 */
export function HeadBox({ head, bg, radius, rightRadius = radius, headWidth, outer, style, children, ...rest }: ViewProps & {
  head?: string | null; bg: string; radius: number; rightRadius?: number; headWidth?: number; outer?: StyleProp<ViewStyle>; children?: ReactNode;
}) {
  const w = headWidth ?? Math.max(radius, 5);
  return (
    <View {...rest} style={[{ flexDirection: "row", alignItems: "stretch" }, outer]}>
      {head ? <View pointerEvents="none" style={{ width: w, backgroundColor: head, borderTopLeftRadius: radius, borderBottomLeftRadius: radius }} /> : null}
      <View style={[{ flexGrow: 1, flexShrink: 1, backgroundColor: bg, borderTopRightRadius: rightRadius, borderBottomRightRadius: rightRadius,
        borderTopLeftRadius: head ? 0 : radius, borderBottomLeftRadius: head ? 0 : radius }, style]}>{children}</View>
    </View>
  );
}
