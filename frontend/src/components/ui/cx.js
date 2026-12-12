// Joins class names and skips empty ones: cx("a", isOn && "b") -> "a b".
export default function cx(...names) {
  return names.filter(Boolean).join(" ");
}
