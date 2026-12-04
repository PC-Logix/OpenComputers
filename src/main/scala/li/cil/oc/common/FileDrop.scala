package li.cil.oc.common

object FileDrop {
  // Keep a complete file in one machine signal, and below the play payload limit.
  val MaxFileSize = 256 * 1024
  val MaxFiles = 16

  def validName(name: String): Boolean =
    name != null && name.nonEmpty && name.length <= 255 && name != "." && name != ".." &&
      !name.exists(c => c == '/' || c == '\\' || c == ':' || Character.isISOControl(c))
}
