UPDATE positions
SET buy_price = 195.05
WHERE symbol = 'NVDA'
  AND user_id = (SELECT id FROM users WHERE username = 'demo');

UPDATE positions
SET buy_price = 685.25
WHERE symbol = 'META'
  AND user_id = (SELECT id FROM users WHERE username = 'demo');
