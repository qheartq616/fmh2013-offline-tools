import io
import struct

from elftools.elf.elffile import ELFFile


def position_independent(original):
    elf = ELFFile(io.BytesIO(original))
    image = bytearray(original)
    code, writable = list(elf.iter_segments('PT_LOAD'))
    relocations = elf.get_section_by_name('.rel.dyn')
    records = list(relocations.iter_relocations())
    index, = [number for number, record in enumerate(records) if record['r_offset'] < writable['p_vaddr']]
    position = records[index]['r_offset']
    assert code['p_offset'] == code['p_vaddr'] == 0
    assert records[index]['r_info'] == 23
    assert struct.unpack_from('<II', original, position - 12) == (0xe28f0004, 0xe5900000)
    target, = struct.unpack_from('<I', original, position)
    assert writable['p_vaddr'] <= target < writable['p_vaddr'] + writable['p_memsz']
    struct.pack_into('<II', image, position - 12, 0xe59f0004, 0xe08f0000)
    struct.pack_into('<I', image, position, target - position)
    start = relocations['sh_offset'] + index * 8
    end = relocations['sh_offset'] + relocations['sh_size']
    image[start:end] = original[start+8:end] + bytes(8)
    section_header = elf['e_shoff'] + elf['e_shentsize'] * elf.get_section_index('.rel.dyn')
    struct.pack_into('<I', image, section_header + 20, relocations['sh_size'] - 8)
    dynamic = elf.get_section_by_name('.dynamic')
    entries = []
    for tag, value in struct.iter_unpack('<II', dynamic.data()):
        if tag == 22:
            continue
        if tag == 18:
            value -= 8
        if tag == 0x6ffffffa:
            assert index < value
            value -= 1
        entries.append(struct.pack('<II', tag, value))
    offset = dynamic['sh_offset']
    image[offset:offset+dynamic['sh_size']] = b''.join(entries) + bytes(8)
    result = ELFFile(io.BytesIO(image))
    assert all(item.entry.d_tag != 'DT_TEXTREL' for item in result.get_section_by_name('.dynamic').iter_tags())
    assert all(item['r_offset'] >= writable['p_vaddr'] for item in result.get_section_by_name('.rel.dyn').iter_relocations())
    assert len(image) == len(original)
    return image
