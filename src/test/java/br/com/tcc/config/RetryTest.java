package br.com.tcc.config;
import org.junit.jupiter.api.Test;
import dev.ai4j.openai4j.OpenAiHttpException;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.output.Response;
import static org.junit.jupiter.api.Assertions.*;
class RetryTest {
@Test void recovery(){int[] n={0};var m=GeminiConfig.comRecuperacao(x->{if(++n[0]==1)throw new RuntimeException(new OpenAiHttpException(503,"secret"));return Response.from(AiMessage.from("ok"));},x->Response.from(AiMessage.from(++n[0]==2?"ok":"error")));assertEquals("ok",m.generate("a"));assertEquals(2,n[0]);}
@Test void failures(){for(int code:new int[]{401,429,503}){int[] n={0};var m=GeminiConfig.comRecuperacao(x->{n[0]++;throw new OpenAiHttpException(code,"secret");},x->{n[0]++;throw new OpenAiHttpException(code,"secret");});var e=assertThrows(IllegalStateException.class,()->m.generate("a"));assertFalse(e.getMessage().contains("secret"));assertEquals(code==503?2:1,n[0]);}}
}
