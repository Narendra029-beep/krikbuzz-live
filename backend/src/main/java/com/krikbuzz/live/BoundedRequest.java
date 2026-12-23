package com.krikbuzz.live;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

/** Materialize only small API request bodies; chunked encoding cannot bypass the limit. */
final class BoundedRequest extends HttpServletRequestWrapper {
  final byte[] body;

  BoundedRequest(HttpServletRequest request) throws IOException {
    super(request);
    body = request.getInputStream().readNBytes(16385);
    if (body.length > 16384) throw new TooLarge();
  }

  static final class TooLarge extends IOException {}

  @Override
  public ServletInputStream getInputStream() {
    ByteArrayInputStream input = new ByteArrayInputStream(body);
    return new ServletInputStream() {
      public int read() {
        return input.read();
      }

      public boolean isFinished() {
        return input.available() == 0;
      }

      public boolean isReady() {
        return true;
      }

      public void setReadListener(ReadListener listener) {
        throw new UnsupportedOperationException();
      }
    };
  }

  @Override
  public BufferedReader getReader() {
    return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
  }

  @Override
  public int getContentLength() {
    return body.length;
  }

  @Override
  public long getContentLengthLong() {
    return body.length;
  }
}
