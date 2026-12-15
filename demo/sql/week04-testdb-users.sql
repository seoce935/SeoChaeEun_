-- Spring Boot를 한 번 실행해 JPA가 기존 testdb 테이블에 age, gender 열을 추가한 뒤 실행하세요.
-- 같은 이름, 나이, 성별의 행이 이미 있으면 다시 추가하지 않습니다.

INSERT INTO `testdb` (`name`, `age`, `gender`)
SELECT '홍길동', 25, '남' FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `testdb`
    WHERE `name` = '홍길동' AND `age` = 25 AND `gender` = '남'
);

INSERT INTO `testdb` (`name`, `age`, `gender`)
SELECT '아저씨', 40, '남' FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `testdb`
    WHERE `name` = '아저씨' AND `age` = 40 AND `gender` = '남'
);

INSERT INTO `testdb` (`name`, `age`, `gender`)
SELECT '김명희', 30, '여' FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `testdb`
    WHERE `name` = '김명희' AND `age` = 30 AND `gender` = '여'
);

INSERT INTO `testdb` (`name`, `age`, `gender`)
SELECT '이철수', 22, '남' FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `testdb`
    WHERE `name` = '이철수' AND `age` = 22 AND `gender` = '남'
);

SELECT `id`, `name`, `age`, `gender`
FROM `testdb`
ORDER BY `id` ASC;
