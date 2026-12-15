package ro.uaic.vros.distance;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.slf4j.MDC;
@Component
class CorrelationFilter extends OncePerRequestFilter {
 @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)throws ServletException,IOException{
  String id=request.getHeader("X-Correlation-ID");
  if(id==null||!id.matches("[A-Za-z0-9._-]{1,80}"))id=java.util.UUID.randomUUID().toString();
  response.setHeader("X-Correlation-ID",id);
  try(var ignored=MDC.putCloseable("jobId",id)){chain.doFilter(request,response);}
 }
}
