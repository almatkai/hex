//! Tailscale interface discovery with a bounded CLI fallback.
use color_eyre::eyre::{Result, eyre};
use std::io::Read;
use std::net::IpAddr;
use std::process::Stdio;
use std::time::{Duration, Instant};

pub(super) fn detect() -> Result<IpAddr> {
    #[cfg(windows)]
    if let Some(ip) = windows_adapter() {
        return Ok(ip);
    }
    #[cfg(windows)]
    let program = std::env::var_os("ProgramFiles")
        .map(std::path::PathBuf::from)
        .map(|p| p.join("Tailscale/tailscale.exe"))
        .filter(|p| p.is_file())
        .unwrap_or_else(|| "tailscale.exe".into());
    #[cfg(not(windows))]
    let program = "tailscale";
    let mut child = crate::desktop::background_process::command(program)
        .args(["ip", "-4"])
        .stdout(Stdio::piped())
        .stderr(Stdio::null())
        .stdin(Stdio::null())
        .spawn()?;
    let stdout = child
        .stdout
        .take()
        .ok_or_else(|| eyre!("Tailscale stdout unavailable"))?;
    let reader = std::thread::spawn(move || {
        let mut bytes = Vec::new();
        stdout.take(4097).read_to_end(&mut bytes).map(|_| bytes)
    });
    let deadline = Instant::now() + Duration::from_secs(2);
    let status = loop {
        match child.try_wait() {
            Ok(Some(status)) => break Some(status),
            Ok(None) if Instant::now() < deadline => std::thread::sleep(Duration::from_millis(20)),
            _ => {
                let _ = child.kill();
                let _ = child.wait();
                break None;
            }
        }
    };
    let bytes = reader
        .join()
        .map_err(|_| eyre!("Tailscale output unavailable"))??;
    if !status.is_some_and(|s| s.success()) || bytes.len() > 4096 {
        return Err(eyre!("Tailscale unavailable"));
    }
    parse(&bytes)
}

#[cfg(windows)]
fn windows_adapter() -> Option<IpAddr> {
    use std::net::Ipv4Addr;
    use std::ptr::null;
    use windows_sys::Win32::Foundation::{ERROR_BUFFER_OVERFLOW, NO_ERROR};
    use windows_sys::Win32::NetworkManagement::IpHelper::{
        GAA_FLAG_SKIP_ANYCAST, GAA_FLAG_SKIP_DNS_SERVER, GAA_FLAG_SKIP_MULTICAST,
        GetAdaptersAddresses, IP_ADAPTER_ADDRESSES_LH,
    };
    use windows_sys::Win32::NetworkManagement::Ndis::IfOperStatusUp;
    use windows_sys::Win32::Networking::WinSock::{AF_INET, SOCKADDR_IN};

    let mut size = 15_000u32;
    for _ in 0..3 {
        if size > 1024 * 1024 {
            return None;
        }
        let mut buffer = vec![0usize; (size as usize).div_ceil(size_of::<usize>())];
        let first = buffer.as_mut_ptr().cast::<IP_ADAPTER_ADDRESSES_LH>();
        // IP Helper writes a linked list whose pointers stay backed by this aligned buffer.
        let status = unsafe {
            GetAdaptersAddresses(
                u32::from(AF_INET),
                GAA_FLAG_SKIP_ANYCAST | GAA_FLAG_SKIP_MULTICAST | GAA_FLAG_SKIP_DNS_SERVER,
                null(),
                first,
                &mut size,
            )
        };
        if status == ERROR_BUFFER_OVERFLOW {
            continue;
        }
        if status != NO_ERROR {
            return None;
        }
        let mut adapter = first;
        while let Some(info) = unsafe { adapter.as_ref() } {
            if info.OperStatus == IfOperStatusUp
                && (interface_name_is(info.FriendlyName, "Tailscale")
                    || interface_name_is(info.Description, "Tailscale Tunnel"))
            {
                let mut unicast = info.FirstUnicastAddress;
                while let Some(entry) = unsafe { unicast.as_ref() } {
                    let address = &entry.Address;
                    if address.iSockaddrLength as usize >= size_of::<SOCKADDR_IN>()
                        && let Some(socket) =
                            unsafe { address.lpSockaddr.cast::<SOCKADDR_IN>().as_ref() }
                        && socket.sin_family == AF_INET
                    {
                        let ip = IpAddr::V4(Ipv4Addr::from(
                            unsafe { socket.sin_addr.S_un.S_addr }.to_ne_bytes(),
                        ));
                        if super::bind_address(ip, 47821).is_ok() {
                            return Some(ip);
                        }
                    }
                    unicast = entry.Next;
                }
            }
            adapter = info.Next;
        }
        return None;
    }
    None
}

#[cfg(windows)]
fn interface_name_is(name: *const u16, expected: &str) -> bool {
    if name.is_null() {
        return false;
    }
    // IP Helper supplies a NUL-terminated string valid for the buffer's lifetime.
    for (index, byte) in expected.bytes().enumerate() {
        let actual = unsafe { *name.add(index) };
        if !u8::try_from(actual).is_ok_and(|actual| actual.eq_ignore_ascii_case(&byte)) {
            return false;
        }
    }
    unsafe { *name.add(expected.len()) == 0 }
}

fn parse(bytes: &[u8]) -> Result<IpAddr> {
    let ip: IpAddr = std::str::from_utf8(bytes)?.trim().parse()?;
    super::bind_address(ip, 47821)?;
    Ok(ip)
}

#[cfg(test)]
mod tests {
    #[test]
    fn remote_detection_refuses_non_tailnet_and_ambiguous_output() {
        for value in [
            "127.0.0.1",
            "0.0.0.0",
            "192.168.1.1",
            "100.63.1.1",
            "100.128.0.1",
            "100.64.1.1\n100.64.2.2",
        ] {
            assert!(super::parse(value.as_bytes()).is_err());
        }
        assert!(super::parse(b"100.64.114.14\r\n").is_ok());
    }
}
