//! Скільки гравців на сервері: звичайний запит стану Minecraft.
use std::io::{Read, Write};
use std::net::{TcpStream, ToSocketAddrs};
use std::time::Duration;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Online {
    pub players: u64,
    pub max: u64,
}

fn varint(mut value: u32, out: &mut Vec<u8>) {
    while value >= 0x80 {
        out.push(value as u8 | 0x80);
        value >>= 7;
    }
    out.push(value as u8);
}

fn read_varint(stream: &mut impl Read) -> Option<u32> {
    let mut value = 0;
    for shift in 0..5 {
        let mut byte = [0];
        stream.read_exact(&mut byte).ok()?;
        value |= u32::from(byte[0] & 0x7f) << (shift * 7);
        if byte[0] & 0x80 == 0 {
            return Some(value);
        }
    }
    None
}

pub fn ping(address: &str) -> Option<Online> {
    let (host, port) = address.rsplit_once(':').unwrap_or((address, "25565"));
    let port: u16 = port.parse().ok()?;
    let wait = Duration::from_secs(4);
    let mut stream = (host, port).to_socket_addrs().ok()?.find_map(|a| TcpStream::connect_timeout(&a, wait).ok())?;
    stream.set_read_timeout(Some(wait)).ok()?;
    stream.set_write_timeout(Some(wait)).ok()?;
    let mut hello = vec![0];
    varint(767, &mut hello);
    varint(host.len() as u32, &mut hello);
    hello.extend(host.as_bytes());
    hello.extend(port.to_be_bytes());
    hello.push(1);
    let mut packet = Vec::new();
    varint(hello.len() as u32, &mut packet);
    packet.extend(hello);
    packet.extend([1, 0]);
    stream.write_all(&packet).ok()?;
    read_varint(&mut stream)?;
    read_varint(&mut stream)?;
    let length = read_varint(&mut stream)?;
    let mut raw = vec![0; (length as usize).min(256 * 1024)];
    stream.read_exact(&mut raw).ok()?;
    let status: serde_json::Value = serde_json::from_slice(&raw).ok()?;
    Some(Online { players: status.pointer("/players/online")?.as_u64()?, max: status.pointer("/players/max")?.as_u64()? })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn reads_a_real_shaped_answer() {
        let listener = std::net::TcpListener::bind("127.0.0.1:0").unwrap();
        let address = listener.local_addr().unwrap().to_string();
        std::thread::spawn(move || {
            let (mut stream, _) = listener.accept().unwrap();
            let mut seen = [0; 8];
            stream.read_exact(&mut seen).unwrap();
            let json = br#"{"version":{"name":"1.21.1","protocol":767},"players":{"max":100,"online":7}}"#;
            let mut body = vec![0];
            varint(json.len() as u32, &mut body);
            body.extend(json);
            let mut packet = Vec::new();
            varint(body.len() as u32, &mut packet);
            packet.extend(body);
            stream.write_all(&packet).unwrap();
        });
        assert_eq!(ping(&address), Some(Online { players: 7, max: 100 }));
        assert_eq!(ping("127.0.0.1:1"), None);
    }
}
