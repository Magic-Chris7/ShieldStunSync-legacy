param(
    [Parameter(Mandatory = $true)][string]$Command,
    [string]$Password = "test123",
    [int]$Port = 25598
)

$client = New-Object System.Net.Sockets.TcpClient
try {
    $client.Connect("127.0.0.1", $Port)
} catch {
    Write-Output "CONNECT_FAILED"
    exit 1
}
$stream = $client.GetStream()

function Send-Packet([int]$id, [int]$type, [string]$body) {
    $bodyBytes = [System.Text.Encoding]::UTF8.GetBytes($body)
    $ms = New-Object System.IO.MemoryStream
    $bw = New-Object System.IO.BinaryWriter($ms)
    $bw.Write([int](4 + 4 + $bodyBytes.Length + 2))
    $bw.Write([int]$id)
    $bw.Write([int]$type)
    $bw.Write($bodyBytes)
    $bw.Write([byte]0)
    $bw.Write([byte]0)
    $bw.Flush()
    $bytes = $ms.ToArray()
    $stream.Write($bytes, 0, $bytes.Length)
    $stream.Flush()
}

function Read-Packet {
    $lenBuf = New-Object byte[] 4
    $read = 0
    while ($read -lt 4) {
        $n = $stream.Read($lenBuf, $read, 4 - $read)
        if ($n -le 0) { return $null }
        $read += $n
    }
    $len = [System.BitConverter]::ToInt32($lenBuf, 0)
    $buf = New-Object byte[] $len
    $read = 0
    while ($read -lt $len) {
        $n = $stream.Read($buf, $read, $len - $read)
        if ($n -le 0) { return $null }
        $read += $n
    }
    $id = [System.BitConverter]::ToInt32($buf, 0)
    $type = [System.BitConverter]::ToInt32($buf, 4)
    $body = [System.Text.Encoding]::UTF8.GetString($buf, 8, $len - 10)
    return @{ Id = $id; Type = $type; Body = $body }
}

Send-Packet 1 3 $Password
$auth = Read-Packet
if ($null -eq $auth -or $auth.Id -ne 1) {
    Write-Output "AUTH_FAILED"
    $client.Close()
    exit 1
}

Send-Packet 2 2 $Command
$response = Read-Packet
$client.Close()

if ($null -ne $response) {
    Write-Output $response.Body
}
