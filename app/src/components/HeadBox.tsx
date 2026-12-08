import type { ReactNode } from "react";
import { View, type StyleProp, type ViewProps, type ViewStyle } from "react-native";

/**
 * A box whose left end is painted in a second colour (an event's calendar colour, user 2026-12-08). The box clips its
 * two parts to its own round corners, so the end is the box's own left part and always fits its outline. The end is
 * about 0.7 of the corner wide (user, 2026-12-08: as wide as the corner was a little much): wide enough that the
 * corner leaves at most half a pixel off its top and bottom; a 4px line under a 10px corner shrank into a crescent.
 * `outer` styles the whole box (size, margins), `style` the coloured body that holds the content (padding, layout).
 */
export function HeadBox({ head, bg, radius, rightRadius = radius, headWidth, outer, style, children, ...rest }: ViewProps & {
  head?: string | null; bg: string; radius: number; rightRadius?: number; headWidth?: number; outer?: StyleProp<ViewStyle>; children?: ReactNode;
}) {
  const w = headWidth ?? Math.max(3, Math.round(radius * 0.7));
  return (
    <View {...rest} style={[{ flexDirection: "row", alignItems: "stretch", overflow: "hidden", borderTopLeftRadius: radius, borderBottomLeftRadius: radius,
      borderTopRightRadius: rightRadius, borderBottomRightRadius: rightRadius }, outer]}>
      {head ? <View pointerEvents="none" style={{ width: w, backgroundColor: head }} /> : null}
      <View style={[{ flexGrow: 1, flexShrink: 1, backgroundColor: bg }, style]}>{children}</View>
    </View>
  );
}
