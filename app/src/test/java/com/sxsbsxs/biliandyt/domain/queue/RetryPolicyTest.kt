package com.sxsbsxs.biliandyt.domain.queue
import org.junit.Assert.*;import org.junit.Test
class RetryPolicyTest {
 @Test fun exponentialDelayIsCapped(){val p=RetryPolicy(5,1000,4000);assertEquals(1000,p.delayForAttempt(1));assertEquals(2000,p.delayForAttempt(2));assertEquals(4000,p.delayForAttempt(8))}
 @Test fun nonRetryableStops(){assertFalse(RetryPolicy().shouldRetry(1,false));assertTrue(RetryPolicy().shouldRetry(1,true))}
}