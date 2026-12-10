"""Read JVM field and method declarations without defining the class."""
import struct

MAX_CLASS_SIZE = 8 * 1024 * 1024
CONSTANT_WIDTH = {
    3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4, 12: 4,
    15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2,
}


def member_declarations(data):
    """Return kind, name, descriptor, and access flags for the declared members."""
    return class_metadata(data)[1]


def class_metadata(data):
    """Return the direct ancestor names and declared members of the class."""
    if len(data) > MAX_CLASS_SIZE or not data.startswith(b"\xca\xfe\xba\xbe"):
        raise ValueError("Invalid Java class")
    position = 8

    def read(size):
        nonlocal position
        if position + size > len(data):
            raise ValueError("Truncated Java class")
        start = position
        position += size
        return start

    def integer(fmt, size):
        return struct.unpack_from(fmt, data, read(size))[0]

    def short():
        return integer(">H", 2)

    def decode(text):
        # Class-file modified UTF-8 represents supplementary characters as surrogate pairs.
        units = text.replace(b"\xc0\x80", b"\0").decode("utf-8", errors="surrogatepass")
        return units.encode("utf-16-le", errors="surrogatepass").decode("utf-16-le")

    constants = short()
    utf8 = {}
    classes = {}
    index = 1
    while index < constants:
        tag = integer(">B", 1)
        if tag == 1:
            length = short()
            offset = read(length)
            utf8[index] = (offset, length)
        elif tag == 7:
            classes[index] = short()
        else:
            width = CONSTANT_WIDTH.get(tag)
            if width is None:
                raise ValueError(f"Unknown constant pool tag {tag}")
            read(width)
            if tag in (5, 6):
                index += 1
        index += 1

    def string(index):
        if index not in utf8:
            raise ValueError("Invalid Java class member name or descriptor")
        offset, length = utf8[index]
        return decode(data[offset:offset + length])

    def class_name(index):
        if index not in classes:
            raise ValueError("Invalid ancestor constant")
        return string(classes[index]).replace("/", ".")

    read(4)  # Class flags and this class.
    super_class = short()
    parents = [class_name(super_class)] if super_class else []
    parents.extend(class_name(short()) for _ in range(short()))
    result = []
    for kind in ("field", "method"):
        for _ in range(short()):
            flags, name, descriptor = short(), string(short()), string(short())
            for _ in range(short()):
                read(2)  # Attribute name index.
                read(integer(">I", 4))
            result.append((kind, name, descriptor, flags))
    return tuple(parents), result
